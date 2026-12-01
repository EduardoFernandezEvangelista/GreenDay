package br.com.senai.greenday.service;

import br.com.senai.greenday.dto.IrrigacaoEntradaDTO;
import br.com.senai.greenday.dto.SugestaoIrrigacaoDTO;
import br.com.senai.greenday.model.Clima;
import br.com.senai.greenday.model.Cultura;
import br.com.senai.greenday.model.Esp32;
import br.com.senai.greenday.model.Irrigacao;
import br.com.senai.greenday.repository.CulturaRepository;
import br.com.senai.greenday.repository.Esp32Repository;
import br.com.senai.greenday.repository.IrrigacaoRepository;
import br.com.senai.greenday.repository.PropriedadeRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Agenda irrigações sem intervenção manual, inicia as que chegaram ao horário
 * e conclui automaticamente as operações conduzidas pelo próprio GreenDay.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class IrrigacaoAutomaticaService {

    private final IrrigacaoRepository irrigacaoRepository;
    private final CulturaRepository culturaRepository;
    private final PropriedadeRepository propriedadeRepository;
    private final Esp32Repository esp32Repository;
    private final IrrigacaoService irrigacaoService;
    private final IrrigacaoSugestaoService sugestaoService;
    private final SensorService sensorService;
    private final ClimaService climaService;
    private final BombaSegurancaService bombaSegurancaService;

    @Value("${greenday.irrigacao.auto-hora:6}")
    private int horaAutomatica;

    @Value("${greenday.irrigacao.auto-umidade-limite:35}")
    private double umidadeLimite;

    @Value("${greenday.irrigacao.vazao-litros-minuto:50}")
    private double vazaoLitrosMinuto;

    @Scheduled(fixedDelayString = "${greenday.irrigacao.auto-check-ms:60000}", initialDelay = 20000)
    public void processarTodas() {
        for (Long propriedadeId : propriedadeRepository.findAllIds()) {
            try {
                processarPropriedade(propriedadeId);
            } catch (Exception erro) {
                log.warn("Falha na rotina automática da propriedade {}: {}", propriedadeId, erro.getMessage());
            }
        }
    }

    /** Também disponível manualmente, para testar a rotina sem esperar o agendamento. */
    public void processarPropriedade(Long propriedadeId) {
        LocalDateTime agora = LocalDateTime.now();
        iniciarDevidos(propriedadeId, agora);
        concluirAutomaticamente(propriedadeId, agora);
        criarAgendamentoAutomatico(propriedadeId, agora);
    }

    private void iniciarDevidos(Long propriedadeId, LocalDateTime agora) {
        for (Irrigacao irrigacao : irrigacaoRepository
                .findByStatusComPropriedade(Irrigacao.Status.AGENDADA)) {
            if (!propriedadeId.equals(irrigacao.getPropriedade().getId())) continue;
            if (irrigacao.getProgramadaPara() == null || irrigacao.getProgramadaPara().isAfter(agora)) continue;
            irrigacaoService.iniciar(propriedadeId, irrigacao.getId());
            comandarBomba(propriedadeId, true);
        }
    }

    private void concluirAutomaticamente(Long propriedadeId, LocalDateTime agora) {
        for (Irrigacao irrigacao : irrigacaoRepository
                .findByStatusComPropriedade(Irrigacao.Status.EM_ANDAMENTO)) {
            if (!propriedadeId.equals(irrigacao.getPropriedade().getId())) continue;
            if (!irrigacao.isAutomatica() || irrigacao.getInicio() == null) continue;

            double vazao = vazaoLitrosMinuto > 0 ? vazaoLitrosMinuto : 50d;
            double volume = irrigacao.getVolumeEstimadoLitros() == null ? 0d : irrigacao.getVolumeEstimadoLitros();
            long minutosPrevistos = Math.max(5L, Math.min(180L, Math.round(volume / vazao)));
            if (Duration.between(irrigacao.getInicio(), agora).toMinutes() < minutosPrevistos) continue;

            comandarBomba(propriedadeId, false);
            double aplicado = irrigacao.getVolumeLitros() != null
                    ? irrigacao.getVolumeLitros() : volume;
            irrigacaoService.concluir(propriedadeId, irrigacao.getId(), aplicado > 0 ? aplicado : 1d);
        }
    }

    private void criarAgendamentoAutomatico(Long propriedadeId, LocalDateTime agora) {
        List<Irrigacao.Status> ativos = List.of(Irrigacao.Status.AGENDADA, Irrigacao.Status.EM_ANDAMENTO);
        LocalDateTime ontem = agora.minusDays(1);

        for (Cultura cultura : culturaRepository.findAllComPropriedade()) {
            if (!propriedadeId.equals(cultura.getPropriedade().getId())) continue;
            if (cultura.getAreaOcupadaHectares() == null || cultura.getAreaOcupadaHectares() <= 0) continue;
            if (irrigacaoRepository.existsByCulturaIdAndStatusInAndProgramadaParaAfter(
                    cultura.getId(), ativos, agora)) continue;
            if (irrigacaoRepository.existsByCulturaIdAndStatusAndInicioAfter(
                    cultura.getId(), Irrigacao.Status.CONCLUIDA, ontem)) continue;

            Double umidade = sensorService.ultimaUmidadeSolo(propriedadeId).orElse(null);
            if (umidade != null && umidade >= umidadeLimite) continue;

            Clima clima = climaService.ultimoOuNull(propriedadeId);
            if (clima != null && clima.getPrecipitacaoMm() != null && clima.getPrecipitacaoMm() >= 5d) continue;

            SugestaoIrrigacaoDTO sugestao = sugestaoService.calcular(propriedadeId, cultura);
            if (sugestao.getLaminaMilimetros() == null || sugestao.getLaminaMilimetros() < 3d) continue;

            IrrigacaoEntradaDTO dados = new IrrigacaoEntradaDTO();
            dados.setCulturaId(cultura.getId());
            dados.setProgramadaPara(proximaHora(agora));
            dados.setLaminaMilimetros(sugestao.getLaminaMilimetros());
            dados.setAutomatica(true);
            dados.setObservacao(limitar("Agendamento automático do GreenDay: " + sugestao.getJustificativa(), 500));
            irrigacaoService.agendar(propriedadeId, dados);
        }
    }

    private void comandarBomba(Long propriedadeId, boolean ligar) {
        for (Esp32 dispositivo : esp32Repository.findByPropriedadeId(propriedadeId)) {
            if (!dispositivo.isOnline()) continue;
            try {
                bombaSegurancaService.acionar(propriedadeId, dispositivo.getId(), ligar);
            } catch (Exception erro) {
                log.warn("Falha ao comandar bomba automática no ESP32 {}: {}",
                        dispositivo.getId(), erro.getMessage());
            }
        }
    }

    private LocalDateTime proximaHora(LocalDateTime agora) {
        int hora = Math.max(0, Math.min(23, horaAutomatica));
        LocalDateTime candidata = agora.withHour(hora).withMinute(0).withSecond(0).withNano(0);
        return candidata.isAfter(agora.plusMinutes(5)) ? candidata : candidata.plusDays(1);
    }

    private String limitar(String texto, int maximo) {
        return texto == null || texto.length() <= maximo ? texto : texto.substring(0, maximo);
    }
}

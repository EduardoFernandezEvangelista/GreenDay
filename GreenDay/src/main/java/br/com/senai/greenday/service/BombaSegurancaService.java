package br.com.senai.greenday.service;

import br.com.senai.greenday.dto.ConsultaEsp32DTO;
import br.com.senai.greenday.model.Alerta;
import br.com.senai.greenday.model.Esp32;
import br.com.senai.greenday.model.Irrigacao;
import br.com.senai.greenday.repository.Esp32Repository;
import br.com.senai.greenday.repository.IrrigacaoRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Limite de segurança da bomba: registra desde quando ela está ligada, desliga
 * automaticamente quando o tempo é excedido e gera alertas em caso de falha no
 * comando enviado ao ESP32.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class BombaSegurancaService {

    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final Esp32Repository esp32Repository;
    private final Esp32Service esp32Service;
    private final AlertaService alertaService;
    private final IrrigacaoRepository irrigacaoRepository;

    @Value("${greenday.bomba.timeout-minutos:120}")
    private int timeoutMinutos;

    /** Comando manual: qualquer falha de comunicação vira alerta na propriedade. */
    public ConsultaEsp32DTO acionar(Long propriedadeId, Long esp32Id, boolean ligar) {
        Esp32 dispositivo = esp32Service.buscarDaPropriedade(esp32Id, propriedadeId);
        ConsultaEsp32DTO resultado = esp32Service.controlarBomba(propriedadeId, esp32Id, ligar);
        if (!resultado.isOnline()) {
            alertaService.criarSeNaoExistir(propriedadeId, Alerta.Tipo.BOMBA_FALHA,
                    Alerta.Severidade.ALTA, "Falha ao " + (ligar ? "ligar" : "desligar")
                            + " a bomba " + nome(dispositivo) + ". " + resultado.getErro());
        }
        return resultado;
    }

    @Scheduled(fixedDelayString = "${greenday.bomba.verificacao-ms:60000}", initialDelay = 30000)
    public void verificarTempoLimite() {
        LocalDateTime agora = LocalDateTime.now();
        int limiteMinutos = Math.max(1, timeoutMinutos);
        LocalDateTime limite = agora.minusMinutes(limiteMinutos);

        for (Esp32 dispositivo : esp32Repository.findAllComPropriedade()) {
            try {
                verificar(dispositivo, limite, limiteMinutos, agora);
            } catch (Exception erro) {
                log.warn("Falha ao verificar limite da bomba {}: {}", dispositivo.getId(), erro.getMessage());
            }
        }
    }

    private void verificar(Esp32 dispositivo, LocalDateTime limite, int limiteMinutos, LocalDateTime agora) {
        if (!Boolean.TRUE.equals(dispositivo.getBombaLigada())) return;
        if (dispositivo.getPropriedade() == null || dispositivo.getPropriedade().getId() == null) return;
        Long propriedadeId = dispositivo.getPropriedade().getId();

        LocalDateTime inicio = dispositivo.getBombaLigadaEm();
        if (inicio == null) {
            dispositivo.setBombaLigadaEm(agora);
            esp32Repository.save(dispositivo);
            return;
        }
        if (inicio.isAfter(limite)) return;

        ConsultaEsp32DTO resultado = esp32Service.controlarBomba(propriedadeId, dispositivo.getId(), false);
        dispositivo.setBombaLigada(false);
        dispositivo.setBombaLigadaEm(null);
        esp32Repository.save(dispositivo);

        String nome = nome(dispositivo);
        if (resultado.isOnline()) {
            alertaService.criarSeNaoExistir(propriedadeId, Alerta.Tipo.BOMBA_TEMPO_LIMITE,
                    Alerta.Severidade.ALTA, "A bomba " + nome + " ficou ligada por mais de "
                            + limiteMinutos + " minutos e foi desligada automaticamente pelo GreenDay. "
                            + "Verifique o agendamento e o fluxo de água antes de religá-la.");
        } else {
            alertaService.criarSeNaoExistir(propriedadeId, Alerta.Tipo.BOMBA_FALHA,
                    Alerta.Severidade.CRITICA, "A bomba " + nome + " excedeu o limite de "
                            + limiteMinutos + " minutos e o comando de desligamento falhou. "
                            + "Verifique o ESP32 imediatamente.");
        }
        falharIrrigacoes(propriedadeId, agora, nome);
    }

    /** A irrigação em andamento é marcada como falha para não inflar o volume aplicado. */
    private void falharIrrigacoes(Long propriedadeId, LocalDateTime agora, String nomeDispositivo) {
        List<Irrigacao> emAndamento = irrigacaoRepository
                .findByStatusAndPropriedadeId(Irrigacao.Status.EM_ANDAMENTO, propriedadeId);
        for (Irrigacao irrigacao : emAndamento) {
            irrigacao.setStatus(Irrigacao.Status.FALHA);
            irrigacao.setFim(agora);
            String observacao = irrigacao.getObservacao() == null ? "" : irrigacao.getObservacao() + " ";
            irrigacao.setObservacao((observacao + "Interrompida em " + agora.format(HORA)
                    + " pelo limite de segurança da bomba " + nomeDispositivo + ".").trim());
            irrigacaoRepository.save(irrigacao);
        }
    }

    private String nome(Esp32 dispositivo) {
        return dispositivo.getApelido() == null || dispositivo.getApelido().isBlank()
                ? "ESP32 " + dispositivo.getId() : dispositivo.getApelido().trim();
    }
}

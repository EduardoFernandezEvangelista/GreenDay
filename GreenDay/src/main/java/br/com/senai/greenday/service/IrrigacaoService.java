package br.com.senai.greenday.service;

import br.com.senai.greenday.dto.IrrigacaoEntradaDTO;
import br.com.senai.greenday.exception.ResourceNotFoundException;
import br.com.senai.greenday.model.Clima;
import br.com.senai.greenday.model.Cultura;
import br.com.senai.greenday.model.Irrigacao;
import br.com.senai.greenday.model.Propriedade;
import br.com.senai.greenday.repository.IrrigacaoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class IrrigacaoService {

    private final IrrigacaoRepository irrigacaoRepository;
    private final PropriedadeService propriedadeService;
    private final CulturaService culturaService;

    /**
     * Cria uma irriga??o sempre vinculada a uma cultura da propriedade.
     *
     * A l?mina ? a informa??o operacional escolhida pelo produtor. A partir
     * dela e da ?rea da cultura, o servidor calcula um volume estimado. Assim
     * o sistema n?o pede ao usu?rio para digitar duas grandezas que podem ser
     * derivadas uma da outra.
     */
    public Irrigacao agendar(Long propriedadeId, IrrigacaoEntradaDTO dados) {
        Propriedade propriedade = propriedadeService.buscarPorId(propriedadeId);

        if (dados == null || dados.getCulturaId() == null) {
            throw new IllegalArgumentException("Selecione a cultura que receber? a irriga??o.");
        }
        if (dados.getProgramadaPara() == null) {
            throw new IllegalArgumentException("Informe a data e hora programadas.");
        }
        if (dados.getProgramadaPara().isBefore(LocalDateTime.now())) {
            throw new IllegalArgumentException("A irriga??o deve ser agendada para uma data futura.");
        }
        if (dados.getLaminaMilimetros() == null || dados.getLaminaMilimetros() <= 0) {
            throw new IllegalArgumentException("A l?mina de irriga??o deve ser maior que zero.");
        }

        Cultura cultura = culturaService.buscarDaPropriedade(dados.getCulturaId(), propriedadeId);
        if (cultura.getAreaOcupadaHectares() == null || cultura.getAreaOcupadaHectares() <= 0) {
            throw new IllegalArgumentException("A cultura precisa possuir uma ?rea maior que zero para calcular a irriga??o.");
        }

        Irrigacao irrigacao = Irrigacao.builder()
                .propriedade(propriedade)
                .cultura(cultura)
                .programadaPara(dados.getProgramadaPara())
                .laminaMilimetros(dados.getLaminaMilimetros())
                .volumeEstimadoLitros(calcularVolumeLitros(cultura.getAreaOcupadaHectares(), dados.getLaminaMilimetros()))
                .observacao(normalizarTexto(dados.getObservacao()))
                .automatica(dados.isAutomatica())
                .status(Irrigacao.Status.AGENDADA)
                .build();

        return irrigacaoRepository.save(irrigacao);
    }

    public List<Irrigacao> listarPorPropriedade(Long propriedadeId) {
        return irrigacaoRepository.findByPropriedadeIdOrderByProgramadaParaDesc(propriedadeId);
    }

    public Irrigacao iniciar(Long propriedadeId, Long id) {
        Irrigacao irrigacao = buscarDaPropriedade(id, propriedadeId);

        if (irrigacao.getStatus() != Irrigacao.Status.AGENDADA) {
            throw new IllegalStateException("Somente uma irriga??o agendada pode ser iniciada.");
        }

        irrigacao.setStatus(Irrigacao.Status.EM_ANDAMENTO);
        irrigacao.setInicio(LocalDateTime.now());
        return irrigacaoRepository.save(irrigacao);
    }

    public Irrigacao concluir(Long propriedadeId, Long id, Double volumeLitros) {
        Irrigacao irrigacao = buscarDaPropriedade(id, propriedadeId);

        if (irrigacao.getStatus() != Irrigacao.Status.EM_ANDAMENTO) {
            throw new IllegalStateException("Somente uma irriga??o em andamento pode ser conclu?da.");
        }
        if (volumeLitros == null || volumeLitros <= 0) {
            throw new IllegalArgumentException("O volume final deve ser maior que zero.");
        }

        irrigacao.setStatus(Irrigacao.Status.CONCLUIDA);
        irrigacao.setFim(LocalDateTime.now());
        irrigacao.setVolumeLitros(volumeLitros);
        return irrigacaoRepository.save(irrigacao);
    }

    public Irrigacao cancelar(Long propriedadeId, Long id) {
        Irrigacao irrigacao = buscarDaPropriedade(id, propriedadeId);

        if (irrigacao.getStatus() != Irrigacao.Status.AGENDADA
                && irrigacao.getStatus() != Irrigacao.Status.EM_ANDAMENTO) {
            throw new IllegalStateException("Somente uma irriga??o agendada ou em andamento pode ser cancelada.");
        }

        irrigacao.setStatus(Irrigacao.Status.CANCELADA);
        return irrigacaoRepository.save(irrigacao);
    }

    public Irrigacao buscarDaPropriedade(Long id, Long propriedadeId) {
        return irrigacaoRepository.findByIdAndPropriedadeId(id, propriedadeId)
                .orElseThrow(() -> new ResourceNotFoundException("Irrigacao nao encontrada na propriedade informada."));
    }

    /** Fator fixo usado em todo o sistema: 1 mm de l?mina sobre 1 ha = 10.000 litros. */
    public double calcularVolumeLitros(double hectares, double laminaMilimetros) {
        return hectares * 10_000d * laminaMilimetros;
    }

    /**
     * Refer?ncia determin?stica de hor?rio de irriga??o. O assistente pode
     * ajustar essa sugest?o usando outras informa??es do contexto da fazenda.
     */
    public String recomendarHorario(Clima clima, Double umidadeSoloPercentual) {
        if (clima != null && clima.getPrecipitacaoMm() != null && clima.getPrecipitacaoMm() >= 5d) {
            return "N?o irrigar hoje: chuva recente de " + numero(clima.getPrecipitacaoMm()) + " mm.";
        }
        if (umidadeSoloPercentual != null && umidadeSoloPercentual >= 70d) {
            return "Aguardar: umidade do solo em " + numero(umidadeSoloPercentual)
                    + "%, acima do ponto de irriga??o.";
        }
        StringBuilder recomendacao = new StringBuilder("Irrigar preferencialmente pela manh? cedo (05h-08h)");
        Double vento = clima == null ? null : clima.getVelocidadeVentoKmh();
        Double temperatura = clima == null ? null : clima.getTemperaturaCelsius();
        if (vento != null && vento >= 20d) {
            recomendacao.append(", evitando o per?odo de maior vento (").append(numero(vento)).append(" km/h)");
        }
        if (temperatura != null && temperatura >= 30d) {
            recomendacao.append("; se n?o for poss?vel pela manh?, usar o final da tarde (ap?s 17h), "
                    + "quando a temperatura cair de ").append(numero(temperatura)).append(" ?C");
        }
        return recomendacao.append(".").toString();
    }

    private String numero(Double valor) {
        return String.format(Locale.ROOT, "%.1f", valor);
    }

    private String normalizarTexto(String texto) {
        if (texto == null) return null;
        String normalizado = texto.trim();
        return normalizado.isBlank() ? null : normalizado;
    }
}

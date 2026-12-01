package br.com.senai.greenday.service;

import br.com.senai.greenday.dto.CatalogoCulturaDTO;
import br.com.senai.greenday.model.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class RelatorioService {

    private final PropriedadeService propriedadeService;
    private final CulturaService culturaService;
    private final SensorService sensorService;
    private final AlertaService alertaService;
    private final IrrigacaoService irrigacaoService;
    private final ApiMeteorologicaService apiMeteorologicaService;
    private final CatalogoCulturaService catalogoCulturaService;

    /**
     * Monta o resumo da propriedade e garante que o clima exibido não fique
     * indefinidamente antigo. O cache é de 10 minutos para evitar uma chamada
     * externa a cada atualização de 10 segundos do dashboard.
     */
    public Map<String, Object> gerarResumoPropriedade(Long propriedadeId) {
        Propriedade propriedade = propriedadeService.buscarPorId(propriedadeId);
        List<Cultura> culturas = culturaService.listarPorPropriedade(propriedadeId);
        List<Sensor> sensores = sensorService.listarPorPropriedade(propriedadeId);
        List<Alerta> alertasNaoLidos = alertaService.listarNaoLidos(propriedadeId);
        List<Irrigacao> irrigacoes = irrigacaoService.listarPorPropriedade(propriedadeId);

        Clima climaAtual = apiMeteorologicaService.obterAtualizado(propriedade);

        List<CatalogoCulturaDTO> recomendacoesRegionais = propriedade.getUf() == null
                ? List.of()
                : catalogoCulturaService.listarPorUf(propriedade.getUf()).stream()
                        .map(CatalogoCulturaDTO::fromEntity)
                        .toList();

        Map<String, Object> resumo = new LinkedHashMap<>();
        resumo.put("propriedade", propriedade.getNome());
        resumo.put("uf", propriedade.getUf());
        resumo.put("cidade", propriedade.getCidade());
        resumo.put("totalCulturas", culturas.size());
        resumo.put("totalSensores", sensores.size());
        resumo.put("alertasNaoLidos", alertasNaoLidos.size());
        resumo.put("totalIrrigacoes", irrigacoes.size());
        resumo.put("climaAtual", climaAtual);
        resumo.put("umidadeSoloAtual", sensorService.ultimaUmidadeSolo(propriedadeId).orElse(null));
        resumo.put("culturasRecomendadasRegiao", recomendacoesRegionais);
        resumo.put("atualizadoEm", LocalDateTime.now().toString());

        // Leituras locais do ESP32 têm prioridade sobre a API meteorológica:
        // representam o que o sensor físico mediu dentro da propriedade.
        Optional<DadosSensor> temperatura = sensorService.ultimaLeitura(
                propriedadeId, Sensor.Tipo.TEMPERATURA);
        Optional<DadosSensor> umidadeAr = sensorService.ultimaLeitura(
                propriedadeId, Sensor.Tipo.UMIDADE_AR);
        Optional<DadosSensor> umidadeSolo = sensorService.ultimaLeitura(
                propriedadeId, Sensor.Tipo.UMIDADE_SOLO);

        resumo.put("temperaturaAtual", temperatura.map(DadosSensor::getValor).orElse(null));
        resumo.put("temperaturaColetadaEm", temperatura.map(DadosSensor::getMedidoEm).orElse(null));
        resumo.put("umidadeArAtual", umidadeAr.map(DadosSensor::getValor).orElse(null));
        resumo.put("umidadeArColetadaEm", umidadeAr.map(DadosSensor::getMedidoEm).orElse(null));
        resumo.put("umidadeSoloColetadaEm", umidadeSolo.map(DadosSensor::getMedidoEm).orElse(null));
        resumo.put("graficoSemana", sensorService.resumoSemanal(propriedadeId));
        return resumo;
    }
}

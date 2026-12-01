package br.com.senai.greenday.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import br.com.senai.greenday.dto.SugestaoIrrigacaoDTO;
import br.com.senai.greenday.model.CatalogoCultura;
import br.com.senai.greenday.model.Clima;
import br.com.senai.greenday.model.Cultura;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.util.Locale;

/** Sugere a lâmina de irrigação usando o catálogo da cultura, sensores, clima e, quando disponível, a IA. */
@Service
public class IrrigacaoSugestaoService {

    private final CulturaService culturaService;
    private final IrrigacaoService irrigacaoService;
    private final SensorService sensorService;
    private final ClimaService climaService;
    private final RestClient restClient;
    private final ObjectMapper objectMapper;
    private final String apiKey;
    private final String modelo;
    private final String baseUrl;

    public IrrigacaoSugestaoService(CulturaService culturaService,
                                    IrrigacaoService irrigacaoService,
                                    SensorService sensorService,
                                    ClimaService climaService,
                                    @Qualifier("iaRapidoRestClient") RestClient restClient,
                                    ObjectMapper objectMapper,
                                    @Value("${greenday.ia.api-key:}") String apiKey,
                                    @Value("${greenday.ia.modelo:gemini-flash-lite-latest}") String modelo,
                                    @Value("${greenday.ia.base-url:https://generativelanguage.googleapis.com/v1beta}") String baseUrl) {
        this.culturaService = culturaService;
        this.irrigacaoService = irrigacaoService;
        this.sensorService = sensorService;
        this.climaService = climaService;
        this.restClient = restClient;
        this.objectMapper = objectMapper;
        this.apiKey = apiKey;
        this.modelo = modelo;
        this.baseUrl = baseUrl;
    }

    public SugestaoIrrigacaoDTO sugerir(Long propriedadeId, Long culturaId) {
        if (culturaId == null) throw new IllegalArgumentException("Selecione a cultura para receber a sugestão.");
        Cultura cultura = culturaService.buscarDaPropriedade(culturaId, propriedadeId);
        SugestaoIrrigacaoDTO calculado = calcular(propriedadeId, cultura);
        SugestaoIa sugestaoIa = consultarIa(cultura, calculado);
        if (sugestaoIa != null && sugestaoIa.lamina() != null
                && sugestaoIa.lamina() >= 1d && sugestaoIa.lamina() <= 200d) {
            double area = cultura.getAreaOcupadaHectares() != null ? cultura.getAreaOcupadaHectares() : 0d;
            return SugestaoIrrigacaoDTO.builder()
                    .laminaMilimetros(arredondar(sugestaoIa.lamina()))
                    .volumeEstimadoLitros(irrigacaoService.calcularVolumeLitros(area, sugestaoIa.lamina()))
                    .justificativa(sugestaoIa.justificativa())
                    .fonte("IA")
                    .build();
        }
        return calculado;
    }

    /** Cálculo determinístico usado como base e também como fallback quando a IA não responde. */
    SugestaoIrrigacaoDTO calcular(Long propriedadeId, Cultura cultura) {
        StringBuilder motivo = new StringBuilder();
        double laminaBase = 20d;
        CatalogoCultura catalogo = cultura.getCatalogoCultura();
        if (catalogo != null) {
            Double minimo = catalogo.getAguaCicloMinMm();
            Double maximo = catalogo.getAguaCicloMaxMm();
            if (minimo != null || maximo != null) {
                double necessidade = minimo != null && maximo != null
                        ? (minimo + maximo) / 2d : (minimo != null ? minimo : maximo);
                String unidade = catalogo.getUnidadeAguaReferencia() == null
                        ? "mm" : catalogo.getUnidadeAguaReferencia().trim();
                double porAplicacao;
                if (unidade.toLowerCase(Locale.ROOT).contains("ano")) {
                    porAplicacao = necessidade / 12d / 2d;
                    motivo.append("Referência anual de ").append(fmt(necessidade)).append(" mm (")
                            .append(unidade).append("), dividida por 12 meses e 2 aplicações mensais");
                } else {
                    Integer ciclo = catalogo.getCicloMedioDias();
                    int aplicacoes = ciclo != null && ciclo > 0
                            ? Math.max(2, (int) Math.round(ciclo / 7d)) : 12;
                    porAplicacao = necessidade / aplicacoes;
                    motivo.append("Necessidade de ").append(fmt(necessidade)).append(" mm (")
                            .append(unidade).append("), dividida por ").append(aplicacoes).append(" aplicações");
                }
                laminaBase = porAplicacao;
            }
            if (catalogo.getFaseCritica() != null && !catalogo.getFaseCritica().isBlank()) {
                motivo.append("; fase crítica: ").append(limitar(catalogo.getFaseCritica().trim(), 90));
            }
        }
        if (motivo.length() == 0) motivo.append("Referência padrão de 20 mm por aplicação");

        double fator = 1d;
        Double umidade = sensorService.ultimaUmidadeSolo(propriedadeId).orElse(null);
        if (umidade == null) {
            motivo.append("; sem leitura de umidade do solo");
        } else if (umidade < 20d) {
            fator *= 1.2d;
            motivo.append("; solo muito seco (").append(fmt(umidade)).append("%): +20%");
        } else if (umidade < 35d) {
            fator *= 1.1d;
            motivo.append("; solo seco (").append(fmt(umidade)).append("%): +10%");
        } else if (umidade > 70d) {
            fator *= 0.5d;
            motivo.append("; solo úmido (").append(fmt(umidade)).append("%): -50%");
        }

        Clima clima = climaService.ultimoOuNull(propriedadeId);
        double precipitacao = clima != null && clima.getPrecipitacaoMm() != null ? clima.getPrecipitacaoMm() : 0d;
        if (precipitacao >= 10d) {
            fator *= 0.6d;
            motivo.append("; chuva recente de ").append(fmt(precipitacao)).append(" mm: -40%");
        } else if (precipitacao >= 5d) {
            fator *= 0.8d;
            motivo.append("; chuva recente de ").append(fmt(precipitacao)).append(" mm: -20%");
        }

        double lamina = Math.max(3d, Math.min(80d, laminaBase * fator));
        double area = cultura.getAreaOcupadaHectares() != null ? cultura.getAreaOcupadaHectares() : 0d;
        return SugestaoIrrigacaoDTO.builder()
                .laminaMilimetros(arredondar(lamina))
                .volumeEstimadoLitros(irrigacaoService.calcularVolumeLitros(area, lamina))
                .justificativa(motivo.append(".").toString())
                .fonte("CÁLCULO")
                .build();
    }

    private SugestaoIa consultarIa(Cultura cultura, SugestaoIrrigacaoDTO calculado) {
        if (apiKey == null || apiKey.isBlank()) return null;
        CatalogoCultura catalogo = cultura.getCatalogoCultura();
        String referencia = catalogo == null ? "não informada"
                : fmt(catalogo.getAguaCicloMinMm() != null ? catalogo.getAguaCicloMinMm() : 0d) + "-"
                  + fmt(catalogo.getAguaCicloMaxMm() != null ? catalogo.getAguaCicloMaxMm() : 0d) + " mm "
                  + (catalogo.getUnidadeAguaReferencia() == null ? "" : catalogo.getUnidadeAguaReferencia());
        String prompt = "Cultura: " + cultura.getNome()
                + "; área: " + fmt(cultura.getAreaOcupadaHectares() != null ? cultura.getAreaOcupadaHectares() : 0d) + " ha"
                + "; referência hídrica do catálogo: " + referencia
                + "; sugestão calculada pelo GreenDay: " + fmt(calculado.getLaminaMilimetros()) + " mm"
                + ". Justificativa do cálculo: " + calculado.getJustificativa()
                + ". Responda APENAS uma linha: LAMINA|valor_em_mm|justificativa curta em português.";
        try {
            ObjectNode corpo = objectMapper.createObjectNode();
            ArrayNode contents = corpo.putArray("contents");
            contents.addObject().putArray("parts").addObject().put("text", prompt);
            ObjectNode instrucao = corpo.putObject("systemInstruction");
            instrucao.putArray("parts").addObject().put("text",
                    "Você é um engenheiro agrônomo. Ajuste a lâmina de irrigação usando os dados informados, "
                            + "sem inventar valores e sem contrariar a referência do catálogo sem explicar o motivo. "
                            + "Responda somente LAMINA|valor|justificativa, com valor numérico entre 1 e 200.");
            ObjectNode geracao = corpo.putObject("generationConfig");
            geracao.put("temperature", 0.2);
            geracao.put("maxOutputTokens", 128);

            JsonNode resposta = restClient.post()
                    .uri(baseUrl + "/models/" + modelo + ":generateContent")
                    .header("x-goog-api-key", apiKey)
                    .header("Content-Type", "application/json")
                    .body(corpo)
                    .retrieve().body(JsonNode.class);
            StringBuilder texto = new StringBuilder();
            if (resposta != null) {
                for (JsonNode parte : resposta.path("candidates").path(0).path("content").path("parts")) {
                    texto.append(parte.path("text").asText(""));
                }
            }
            return extrairSugestao(texto.toString());
        } catch (Exception erro) {
            return null;
        }
    }

    SugestaoIa extrairSugestao(String texto) {
        if (texto == null) return null;
        for (String linha : texto.split("\\R")) {
            String conteudo = linha.trim();
            if (!conteudo.startsWith("LAMINA|")) continue;
            String[] partes = conteudo.split("\\|", 3);
            if (partes.length < 3) continue;
            try {
                double valor = Double.parseDouble(partes[1].trim().replace(',', '.'));
                String justificativa = partes[2].trim();
                if (justificativa.isBlank()) {
                    justificativa = "Sugestão ajustada pela IA com base nos dados cadastrados.";
                }
                return new SugestaoIa(valor, limitar(justificativa, 400));
            } catch (NumberFormatException ignorado) {
                // Linha inválida: tenta a próxima.
            }
        }
        return null;
    }

    record SugestaoIa(Double lamina, String justificativa) { }

    private double arredondar(double valor) {
        return Math.round(valor * 10d) / 10d;
    }

    private String fmt(Double valor) {
        return String.format(Locale.ROOT, "%.1f", valor);
    }

    private String limitar(String texto, int maximo) {
        return texto.length() <= maximo ? texto : texto.substring(0, maximo);
    }
}

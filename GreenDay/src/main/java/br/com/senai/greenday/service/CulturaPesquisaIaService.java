package br.com.senai.greenday.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import br.com.senai.greenday.dto.CatalogoCulturaDTO;
import br.com.senai.greenday.exception.IaIndisponivelException;
import br.com.senai.greenday.model.CatalogoCultura;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.text.Normalizer;
import java.util.LinkedHashSet;
import java.util.Locale;

/**
 * Pesquisa agron�mica feita pela IA quando o produtor digita uma cultura que
 * ainda n�o existe no cat�logo do GreenDay. O resultado pode ser adicionado ao
 * cat�logo e usado normalmente no cadastro da planta��o.
 */
@Service
public class CulturaPesquisaIaService {

    private static final String FONTE = "Pesquisa IA GreenDay ??" conferir com engenheiro agr�nomo";

    private final RestClient restClient;
    private final ObjectMapper objectMapper;
    private final CatalogoCulturaService catalogoCulturaService;
    private final String apiKey;
    private final String modelo;
    private final String baseUrl;

    public CulturaPesquisaIaService(@Qualifier("iaRapidoRestClient") RestClient restClient,
                                    ObjectMapper objectMapper,
                                    CatalogoCulturaService catalogoCulturaService,
                                    @Value("${greenday.ia.api-key:}") String apiKey,
                                    @Value("${greenday.ia.modelo:gemini-flash-lite-latest}") String modelo,
                                    @Value("${greenday.ia.base-url:https://generativelanguage.googleapis.com/v1beta}") String baseUrl) {
        this.restClient = restClient;
        this.objectMapper = objectMapper;
        this.catalogoCulturaService = catalogoCulturaService;
        this.apiKey = apiKey;
        this.modelo = modelo;
        this.baseUrl = baseUrl;
    }

    public CatalogoCulturaDTO pesquisar(String nome) {
        String termo = nome == null ? "" : nome.trim().replaceAll("\\s+", " ");
        if (termo.length() < 2) {
            throw new IllegalArgumentException("Digite o nome da cultura para pesquisar.");
        }
        if (apiKey == null || apiKey.isBlank()) {
            throw new IaIndisponivelException(
                    "A pesquisa com IA ainda n�o foi configurada. Defina a vari�vel GEMINI_API_KEY e reinicie o servidor.");
        }

        ObjectNode corpo = objectMapper.createObjectNode();
        ArrayNode contents = corpo.putArray("contents");
        contents.addObject().putArray("parts").addObject().put("text",
                "Pesquise informa��es agron�micas sobre a cultura '" + limitar(termo, 120)
                        + "' no contexto brasileiro. Responda APENAS um objeto JSON v�lido, sem markdown, "
                        + "com as chaves: nome, nomeCientifico, categoria, descricao, climaPreferencial, "
                        + "aguaCicloMinMm, aguaCicloMaxMm, unidadeAguaReferencia, cicloMedioDias, faseCritica, "
                        + "orientacaoUmidadeSolo, soloIdeal, preparoSolo, adubacao, espacamento, "
                        + "profundidadePlantio, manejoIrrigacao, colheita, principaisPragas. "
                        + "Use n�meros para os campos num�ricos e null quando n�o houver informa��o confi�vel. "
                        + "A refer�ncia h�drica � o total de mm por ciclo da cultura.");

        ObjectNode instrucao = corpo.putObject("systemInstruction");
        instrucao.putArray("parts").addObject().put("text",
                "Voc� � um engenheiro agr�nomo brasileiro. Forne�a referências gerais e conservadoras, "
                        + "explicitamente sujeitas � confirma��o local. Nunca invente valores: use null quando "
                        + "n�o souber. Responda somente o JSON solicitado, sem texto adicional.");

        ObjectNode geracao = corpo.putObject("generationConfig");
        geracao.put("temperature", 0.2);
        geracao.put("maxOutputTokens", 1024);

        JsonNode resposta;
        try {
            resposta = restClient.post()
                    .uri(baseUrl + "/models/" + modelo + ":generateContent")
                    .header("x-goog-api-key", apiKey)
                    .header("Content-Type", "application/json")
                    .body(corpo)
                    .retrieve().body(JsonNode.class);
        } catch (Exception erro) {
            throw new IaIndisponivelException("N�o foi poss�vel pesquisar a cultura agora. Tente novamente em instantes.");
        }

        StringBuilder texto = new StringBuilder();
        if (resposta != null) {
            for (JsonNode parte : resposta.path("candidates").path(0).path("content").path("parts")) {
                texto.append(parte.path("text").asText(""));
            }
        }
        JsonNode dados = converterJson(texto.toString());
        return montarDto(dados, termo);
    }

    /** Salva a pesquisa no cat�logo para que a cultura possa ser selecionada no formul�rio. */
    public CatalogoCulturaDTO adicionarAoCatalogo(CatalogoCulturaDTO pesquisa) {
        if (pesquisa == null || pesquisa.getNome() == null || pesquisa.getNome().isBlank()) {
            throw new IllegalArgumentException("A pesquisa n�o cont�m um nome de cultura v�lido.");
        }
        String codigo = pesquisa.getCodigo() == null || pesquisa.getCodigo().isBlank()
                ? gerarCodigo(pesquisa.getNome()) : normalizarCodigo(pesquisa.getCodigo());
        CatalogoCultura entidade = CatalogoCultura.builder()
                .codigo(codigo)
                .nome(pesquisa.getNome().trim())
                .categoria(pesquisa.getCategoria())
                .nomeCientifico(pesquisa.getNomeCientifico())
                .descricao(pesquisa.getDescricao())
                .climaPreferencial(pesquisa.getClimaPreferencial())
                .temperaturaMinC(pesquisa.getTemperaturaMinC())
                .temperaturaIdealMinC(pesquisa.getTemperaturaIdealMinC())
                .temperaturaIdealMaxC(pesquisa.getTemperaturaIdealMaxC())
                .temperaturaMaxC(pesquisa.getTemperaturaMaxC())
                .aguaCicloMinMm(pesquisa.getAguaCicloMinMm())
                .aguaCicloMaxMm(pesquisa.getAguaCicloMaxMm())
                .unidadeAguaReferencia(pesquisa.getUnidadeAguaReferencia() == null
                        ? "mm/ciclo" : pesquisa.getUnidadeAguaReferencia())
                .phMin(pesquisa.getPhMin())
                .phMax(pesquisa.getPhMax())
                .fatorDeplecaoMinP(pesquisa.getFatorDeplecaoMinP())
                .fatorDeplecaoMaxP(pesquisa.getFatorDeplecaoMaxP())
                .sensibilidadeAgua(pesquisa.getSensibilidadeAgua())
                .orientacaoUmidadeSolo(pesquisa.getOrientacaoUmidadeSolo())
                .cicloMedioDias(pesquisa.getCicloMedioDias())
                .cicloReferencia(pesquisa.getCicloReferencia())
                .faseCritica(pesquisa.getFaseCritica())
                .estadosRecomendados(new LinkedHashSet<>())
                .soloIdeal(pesquisa.getSoloIdeal())
                .preparoSolo(pesquisa.getPreparoSolo())
                .adubacao(pesquisa.getAdubacao())
                .espacamento(pesquisa.getEspacamento())
                .profundidadePlantio(pesquisa.getProfundidadePlantio())
                .manejoIrrigacao(pesquisa.getManejoIrrigacao())
                .colheita(pesquisa.getColheita())
                .posColheita(pesquisa.getPosColheita())
                .principaisPragas(pesquisa.getPrincipaisPragas())
                .fonte(FONTE)
                .build();

        catalogoCulturaService.criarSeNaoExistir(entidade);
        return catalogoCulturaService.buscarPorCodigo(codigo)
                .map(CatalogoCulturaDTO::fromEntity)
                .orElseThrow(() -> new IllegalStateException("N�o foi poss�vel localizar a cultura ap�s salvar."));
    }

    private CatalogoCulturaDTO montarDto(JsonNode dados, String termo) {
        String nome = texto(dados, "nome");
        if (nome == null || nome.isBlank()) nome = termo;
        return CatalogoCulturaDTO.builder()
                .codigo(gerarCodigo(nome))
                .nome(limitar(nome, 120))
                .categoria(limitar(texto(dados, "categoria"), 80))
                .nomeCientifico(limitar(texto(dados, "nomeCientifico"), 160))
                .descricao(limitar(texto(dados, "descricao"), 1000))
                .climaPreferencial(limitar(texto(dados, "climaPreferencial"), 800))
                .aguaCicloMinMm(numero(dados, "aguaCicloMinMm"))
                .aguaCicloMaxMm(numero(dados, "aguaCicloMaxMm"))
                .unidadeAguaReferencia("mm/ciclo")
                .cicloMedioDias(inteiro(dados, "cicloMedioDias"))
                .faseCritica(limitar(texto(dados, "faseCritica"), 1000))
                .orientacaoUmidadeSolo(limitar(texto(dados, "orientacaoUmidadeSolo"), 1000))
                .soloIdeal(texto(dados, "soloIdeal"))
                .preparoSolo(texto(dados, "preparoSolo"))
                .adubacao(texto(dados, "adubacao"))
                .espacamento(texto(dados, "espacamento"))
                .profundidadePlantio(texto(dados, "profundidadePlantio"))
                .manejoIrrigacao(texto(dados, "manejoIrrigacao"))
                .colheita(texto(dados, "colheita"))
                .principaisPragas(texto(dados, "principaisPragas"))
                .fonte(FONTE)
                .build();
    }

    private JsonNode converterJson(String texto) {
        String limpo = texto == null ? "" : texto.replace("```json", "").replace("```", "").trim();
        int inicio = limpo.indexOf('{');
        int fim = limpo.lastIndexOf('}');
        if (inicio < 0 || fim <= inicio) {
            throw new IaIndisponivelException("A IA n�o retornou informa��es estruturadas para esta cultura.");
        }
        try {
            return objectMapper.readTree(limpo.substring(inicio, fim + 1));
        } catch (Exception erro) {
            throw new IaIndisponivelException("N�o foi poss�vel interpretar as informa��es da cultura.");
        }
    }

    private String gerarCodigo(String nome) {
        String base = Normalizer.normalize(nome, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toUpperCase(Locale.ROOT)
                .replaceAll("[^A-Z0-9]+", "_")
                .replaceAll("^_+|_+$", "");
        if (base.isBlank()) base = "CULTURA";
        return limitar("IA_" + base, 60);
    }

    private String normalizarCodigo(String codigo) {
        String base = codigo.trim().toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9_]+", "_");
        return base.startsWith("IA_") ? limitar(base, 60) : limitar("IA_" + base, 60);
    }

    private String texto(JsonNode no, String campo) {
        JsonNode valor = no == null ? null : no.get(campo);
        if (valor == null || valor.isNull()) return null;
        String resultado = valor.isValueNode() ? valor.asText() : "";
        return resultado.isBlank() ? null : resultado.trim();
    }

    private Double numero(JsonNode no, String campo) {
        JsonNode valor = no == null ? null : no.get(campo);
        if (valor == null || valor.isNull()) return null;
        try {
            double numero = valor.isNumber()
                    ? valor.asDouble() : Double.parseDouble(valor.asText().replace(',', '.'));
            return Double.isFinite(numero) ? numero : null;
        } catch (NumberFormatException erro) {
            return null;
        }
    }

    private Integer inteiro(JsonNode no, String campo) {
        Double valor = numero(no, campo);
        return valor == null ? null : (int) Math.round(valor);
    }

    private String limitar(String texto, int maximo) {
        return texto == null || texto.length() <= maximo ? texto : texto.substring(0, maximo);
    }
}

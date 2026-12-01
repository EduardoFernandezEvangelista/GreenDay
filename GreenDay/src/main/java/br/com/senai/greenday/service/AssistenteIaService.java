package br.com.senai.greenday.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import br.com.senai.greenday.dto.ConsultaIaDTO;
import br.com.senai.greenday.dto.RespostaIaDTO;
import br.com.senai.greenday.exception.IaIndisponivelException;
import br.com.senai.greenday.model.Alerta;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicReference;

@Service
@Slf4j
public class AssistenteIaService {

    private static final int MAX_MENSAGENS_HISTORICO = 12;
    private static final int MAX_CARACTERES_PERGUNTA = 2000;
    private static final int MAX_CARACTERES_CONTEUDO = 4000;
    private static final int MAX_CARACTERES_CONTEXTO = 10000;

    private static final List<String> MODELOS_RESERVA = List.of(
            "gemini-flash-lite-latest", "gemma-4-31b-it", "gemini-3.5-flash-lite",
            "gemini-3.1-flash-lite", "gemini-3.8-flash");

    private static final String INSTRUCOES_SISTEMA = """
            Você é o assistente agrícola do GreenDay, um sistema brasileiro de gestão de fazendas.
            Responda sempre em português do Brasil, de forma clara, prática e acolhedora.
            Seu foco exclusivo é agricultura: culturas, solo, adubação, irrigação, pragas e doenças,
            clima, plantio, colheita, armazenagem, máquinas agrícolas, agricultura familiar e sustentabilidade.
            Considere o contexto brasileiro (clima tropical, cerrado, safras e regiões produtoras) quando relevante.
            Você tem liberdade para calcular e recomendar usando os dados cadastrados no contexto:
            - Gasto de água: 1 mm de lâmina sobre 1 ha equivale a 10.000 litros. Some os volumes estimados e
              aplicados, compare com a necessidade hídrica da cultura e mostre a conta e os dados usados.
            - Horários de irrigação: prefira manhã cedo ou final da tarde; evite irrigar com chuva recente,
              vento forte ou solo já úmido. Use o clima e a umidade do solo do contexto e a referência calculada.
            - Colheita: estime pela data de plantio somada ao ciclo da cultura; apresente a data cadastrada,
              a data calculada e os dias restantes, com a ressalva de que é estimativa referencial.
            - Conexão IoT: se um dispositivo estiver offline ou sem telemetria recente, avise de forma destacada
              e sugira verificar Wi-Fi, IP e a coleta automática do GreenDay.
            - Informações pendentes: se faltar dado necessário, pergunte ao produtor de forma objetiva, uma coisa
              por vez, e indique onde cadastrá-lo; nunca invente valores.
            Sempre que os dados indicarem risco real (seca, umidade excessiva, pragas ou dispositivo sem conexão),
            registre alertas incluindo ao final da resposta uma linha por alerta, exatamente assim:
            ALERTA|<TIPO>|<SEVERIDADE>|<MENSAGEM CURTA>
            Use TIPO entre SECA, GEADA, PRAGA, UMIDADE_BAIXA, UMIDADE_ALTA, DISPOSITIVO_OFFLINE,
            BOMBA_FALHA, BOMBA_TEMPO_LIMITE, OUTRO e SEVERIDADE entre BAIXA, MEDIA, ALTA, CRITICA.
            Não use esse formato se não houver risco.
            Em temas de alto risco, como defensivos e dosagens, oriente o produtor a confirmar com um
            engenheiro agrônomo e a seguir a bula e a legislação local.
            Quando não tiver certeza, diga isso explicitamente; nunca invente dados.
            Se o assunto fugir da agricultura, explique com gentileza que você só responde sobre temas
            agrícolas e sugira um exemplo de pergunta útil.
            """;

    private final RestClient restClient;
    private final ObjectMapper objectMapper;
    private final String apiKey;
    private final String modelo;
    private final String baseUrl;
    private final AtomicReference<String> ultimoModeloFuncional = new AtomicReference<>();

    public AssistenteIaService(@Qualifier("iaRestClient") RestClient restClient,
                               ObjectMapper objectMapper,
                               @Value("${greenday.ia.api-key:}") String apiKey,
                                @Value("${greenday.ia.modelo:gemini-flash-lite-latest}") String modelo,
                               @Value("${greenday.ia.base-url:https://generativelanguage.googleapis.com/v1beta}") String baseUrl) {
        this.restClient = restClient;
        this.objectMapper = objectMapper;
        this.apiKey = apiKey;
        this.modelo = modelo;
        this.baseUrl = baseUrl;
    }

    public RespostaIaDTO perguntar(ConsultaIaDTO consulta) {
        return perguntar(consulta, "");
    }

    public RespostaIaDTO perguntar(ConsultaIaDTO consulta, String contexto) {
        if (consulta == null || consulta.getPergunta() == null || consulta.getPergunta().isBlank()) {
            throw new IllegalArgumentException("Escreva uma pergunta para o assistente.");
        }
        if (apiKey == null || apiKey.isBlank()) {
            throw new IaIndisponivelException(
                    "O assistente de IA ainda não foi configurado. Defina a variável de ambiente GEMINI_API_KEY e reinicie o servidor.");
        }

        ObjectNode corpo = montarCorpoRequisicao(consulta, contexto);

        List<String> candidatos = new ArrayList<>();
        String preferido = ultimoModeloFuncional.get();
        if (preferido != null && !preferido.isBlank()) {
            candidatos.add(preferido);
        }
        candidatos.add(modelo);
        for (String reserva : MODELOS_RESERVA) {
            if (!candidatos.contains(reserva)) {
                candidatos.add(reserva);
            }
        }

        for (String candidato : candidatos) {
            for (int tentativa = 1; tentativa <= 2; tentativa++) {
                JsonNode resposta;
                try {
                    resposta = restClient.post()
                            .uri(baseUrl + "/models/" + candidato + ":generateContent")
                            .header("x-goog-api-key", apiKey)
                            .header("Content-Type", "application/json")
                            .body(corpo)
                            .retrieve()
                            .body(JsonNode.class);
                } catch (HttpStatusCodeException ex) {
                    int status = ex.getStatusCode().value();
                    if ((status == 429 || status == 503) && tentativa == 1) {
                        continue;
                    }
                    if (status == 404 || status == 429 || status == 503) {
                        log.warn("Modelo {} indisponível (HTTP {}); tentando alternativa.", candidato, status);
                        break;
                    }
                    log.warn("Falha ao consultar o Gemini ({}): {}", candidato, ex.getMessage());
                    throw new IaIndisponivelException(
                            "Não foi possível falar com o assistente de IA agora. Tente novamente em instantes.");
                } catch (RestClientException ex) {
                    log.warn("Falha ao consultar o Gemini ({}): {}", candidato, ex.getMessage());
                    throw new IaIndisponivelException(
                            "Não foi possível falar com o assistente de IA agora. Tente novamente em instantes.");
                }

                String texto = extrairResposta(resposta);
                ultimoModeloFuncional.set(candidato);
                return RespostaIaDTO.builder()
                        .resposta(texto)
                        .modelo(candidato)
                        .build();
            }
        }

        throw new IaIndisponivelException(
                "Não foi possível falar com o assistente de IA agora. Tente novamente em instantes.");
    }

    ObjectNode montarCorpoRequisicao(ConsultaIaDTO consulta) {
        return montarCorpoRequisicao(consulta, "");
    }

    ObjectNode montarCorpoRequisicao(ConsultaIaDTO consulta, String contexto) {
        ObjectNode corpo = objectMapper.createObjectNode();

        ArrayNode contents = corpo.putArray("contents");
        for (ConsultaIaDTO.Mensagem mensagem : historicoNormalizado(consulta.getHistorico())) {
            adicionarMensagem(contents, mensagem.getPapel(), mensagem.getConteudo());
        }
        adicionarMensagem(contents, "user", limitar(consulta.getPergunta().trim(), MAX_CARACTERES_PERGUNTA));

        String instrucoes = INSTRUCOES_SISTEMA;
        if (contexto != null && !contexto.isBlank()) {
            instrucoes += "\n\n" + limitar(contexto, MAX_CARACTERES_CONTEXTO);
        }

        ObjectNode instrucao = corpo.putObject("systemInstruction");
        instrucao.putArray("parts").addObject().put("text", instrucoes);

        ObjectNode geracao = corpo.putObject("generationConfig");
        geracao.put("temperature", 0.4);
        geracao.put("maxOutputTokens", 4096);

        return corpo;
    }

    String extrairResposta(JsonNode resposta) {
        if (resposta == null) {
            throw new IaIndisponivelException("O assistente de IA retornou uma resposta vazia.");
        }
        if (resposta.has("error")) {
            String motivo = resposta.path("error").path("message").asText("erro desconhecido");
            log.warn("Erro retornado pelo Gemini: {}", motivo);
            throw new IaIndisponivelException("O assistente de IA recusou a consulta: " + motivo);
        }

        String bloqueio = resposta.path("promptFeedback").path("blockReason").asText("");
        if (!bloqueio.isEmpty()) {
            throw new IaIndisponivelException(
                    "A pergunta foi bloqueada pelo filtro de segurança do modelo. Reformule e tente novamente.");
        }

        JsonNode candidato = resposta.path("candidates").path(0);
        StringBuilder texto = new StringBuilder();
        for (JsonNode parte : candidato.path("content").path("parts")) {
            texto.append(parte.path("text").asText(""));
        }

        if (texto.isEmpty()) {
            String motivo = candidato.path("finishReason").asText("sem conteúdo");
            throw new IaIndisponivelException(
                    "O assistente de IA não gerou uma resposta (" + motivo + "). Tente reformular a pergunta.");
        }
        return texto.toString().trim();
    }

    /** Converte as linhas ALERTA|<TIPO>|<SEVERIDADE>|<MENSAGEM> em alertas validados do domínio. */
    public List<SugestaoAlerta> extrairAlertas(String resposta) {
        if (resposta == null || resposta.isBlank()) return List.of();
        List<SugestaoAlerta> alertas = new ArrayList<>();
        for (String linha : resposta.split("\\R")) {
            String texto = linha.trim();
            if (!texto.startsWith("ALERTA|")) continue;
            String[] partes = texto.split("\\|", 4);
            if (partes.length < 4) continue;
            try {
                Alerta.Tipo tipo = Alerta.Tipo.valueOf(partes[1].trim().toUpperCase(Locale.ROOT));
                Alerta.Severidade severidade = Alerta.Severidade.valueOf(partes[2].trim().toUpperCase(Locale.ROOT));
                String mensagem = partes[3].trim();
                if (mensagem.isBlank()) continue;
                alertas.add(new SugestaoAlerta(tipo, severidade, limitar(mensagem, 500)));
                if (alertas.size() >= 3) break;
            } catch (IllegalArgumentException ignorado) {
                // Linha inválida é descartada sem afetar o restante da resposta.
            }
        }
        return alertas;
    }

    /** Remove as linhas de comando de alerta antes de exibir e salvar a resposta. */
    public String removerAlertas(String resposta) {
        if (resposta == null) return null;
        StringBuilder limpo = new StringBuilder();
        for (String linha : resposta.split("\\R")) {
            if (linha.trim().startsWith("ALERTA|")) continue;
            if (limpo.length() > 0) limpo.append('\n');
            limpo.append(linha);
        }
        return limpo.toString().trim();
    }

    public record SugestaoAlerta(Alerta.Tipo tipo, Alerta.Severidade severidade, String mensagem) { }

    private List<ConsultaIaDTO.Mensagem> historicoNormalizado(List<ConsultaIaDTO.Mensagem> historico) {
        List<ConsultaIaDTO.Mensagem> normalizado = new ArrayList<>();
        if (historico == null) {
            return normalizado;
        }

        int inicio = Math.max(0, historico.size() - MAX_MENSAGENS_HISTORICO);
        for (int i = inicio; i < historico.size(); i++) {
            ConsultaIaDTO.Mensagem mensagem = historico.get(i);
            if (mensagem == null || mensagem.getConteudo() == null || mensagem.getConteudo().isBlank()) {
                continue;
            }
            String papel = mensagem.getPapel();
            if (!"user".equals(papel) && !"model".equals(papel)) {
                continue;
            }
            if (!normalizado.isEmpty() && normalizado.get(normalizado.size() - 1).getPapel().equals(papel)) {
                continue;
            }
            normalizado.add(ConsultaIaDTO.Mensagem.builder()
                    .papel(papel)
                    .conteudo(limitar(mensagem.getConteudo().trim(), MAX_CARACTERES_CONTEUDO))
                    .build());
        }

        while (!normalizado.isEmpty() && !"user".equals(normalizado.get(0).getPapel())) {
            normalizado.remove(0);
        }
        while (!normalizado.isEmpty() && "user".equals(normalizado.get(normalizado.size() - 1).getPapel())) {
            normalizado.remove(normalizado.size() - 1);
        }
        return normalizado;
    }

    private void adicionarMensagem(ArrayNode contents, String papel, String texto) {
        ObjectNode mensagem = contents.addObject();
        mensagem.put("role", papel);
        mensagem.putArray("parts").addObject().put("text", texto);
    }

    private String limitar(String texto, int maximo) {
        return texto.length() <= maximo ? texto : texto.substring(0, maximo);
    }
}
package br.com.senai.greenday.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import br.com.senai.greenday.dto.ConsultaIaDTO;
import br.com.senai.greenday.exception.IaIndisponivelException;
import br.com.senai.greenday.model.Alerta;
import br.com.senai.greenday.service.AssistenteIaService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AssistenteIaServiceTest {

    private final ObjectMapper objectMapper = new ObjectMapper();
    private AssistenteIaService service;

    @BeforeEach
    void setUp() {
        service = new AssistenteIaService(null, objectMapper, "chave-teste", "gemini-2.5-flash",
                "https://generativelanguage.googleapis.com/v1beta");
    }

    @Test
    void deveRejeitarPerguntaVazia() {
        assertThrows(IllegalArgumentException.class, () -> service.perguntar(null));
        assertThrows(IllegalArgumentException.class,
                () -> service.perguntar(ConsultaIaDTO.builder().pergunta("   ").build()));
    }

    @Test
    void deveAvisarQuandoChaveNaoEstiverConfigurada() {
        AssistenteIaService semChave = new AssistenteIaService(null, objectMapper, "", "gemini-2.5-flash",
                "https://generativelanguage.googleapis.com/v1beta");

        IaIndisponivelException ex = assertThrows(IaIndisponivelException.class,
                () -> semChave.perguntar(ConsultaIaDTO.builder().pergunta("Como plantar milho?").build()));
        assertTrue(ex.getMessage().contains("GEMINI_API_KEY"));
    }

    @Test
    void deveMontarRequisicaoComPerguntaInstrucoesEConfiguracao() {
        ObjectNode corpo = service.montarCorpoRequisicao(
                ConsultaIaDTO.builder().pergunta("  Como plantar milho?  ").build());

        JsonNode contents = corpo.path("contents");
        assertEquals(1, contents.size());
        assertEquals("user", contents.path(0).path("role").asText());
        assertEquals("Como plantar milho?", contents.path(0).path("parts").path(0).path("text").asText());
        assertFalse(corpo.path("systemInstruction").path("parts").path(0).path("text").asText().isBlank());
        assertTrue(corpo.path("generationConfig").path("maxOutputTokens").asInt() > 0);
    }

    @Test
    void deveIncluirContextoDoBancoNasInstrucoesDoSistema() {
        ObjectNode corpo = service.montarCorpoRequisicao(
                ConsultaIaDTO.builder().pergunta("Quando plantar milho?").build(),
                "DADOS DA FAZENDA: Fazenda Sol, Goi�nia/GO");

        String instrucoes = corpo.path("systemInstruction").path("parts").path(0).path("text").asText();
        assertTrue(instrucoes.contains("DADOS DA FAZENDA: Fazenda Sol, Goi�nia/GO"));
        assertTrue(instrucoes.contains("Voc� � o assistente agr�cola do GreenDay"));
    }

    @Test
    void deveIncluirHistoricoAlternadoAntesDaPergunta() {
        List<ConsultaIaDTO.Mensagem> historico = List.of(
                ConsultaIaDTO.Mensagem.builder().papel("user").conteudo("O que � NPK?").build(),
                ConsultaIaDTO.Mensagem.builder().papel("model").conteudo("?? a sigla para nitrog�nio, f�sforo e pot�ssio.").build());

        ObjectNode corpo = service.montarCorpoRequisicao(ConsultaIaDTO.builder()
                .pergunta("Qual a dose para milho?")
                .historico(historico)
                .build());

        JsonNode contents = corpo.path("contents");
        assertEquals(3, contents.size());
        assertEquals("user", contents.path(0).path("role").asText());
        assertEquals("model", contents.path(1).path("role").asText());
        assertEquals("user", contents.path(2).path("role").asText());
        assertEquals("Qual a dose para milho?", contents.path(2).path("parts").path(0).path("text").asText());
    }

    @Test
    void deveDescartarHistoricoInvalidoOuForaDeOrdem() {
        List<ConsultaIaDTO.Mensagem> historico = List.of(
                ConsultaIaDTO.Mensagem.builder().papel("model").conteudo("resposta solta no in�cio").build(),
                ConsultaIaDTO.Mensagem.builder().papel("user").conteudo("pergunta v�lida").build(),
                ConsultaIaDTO.Mensagem.builder().papel("user").conteudo("pergunta duplicada").build(),
                ConsultaIaDTO.Mensagem.builder().papel("admin").conteudo("papel inv�lido").build(),
                ConsultaIaDTO.Mensagem.builder().papel("model").conteudo("   ").build(),
                ConsultaIaDTO.Mensagem.builder().papel("model").conteudo("resposta v�lida").build(),
                ConsultaIaDTO.Mensagem.builder().papel("user").conteudo("pergunta final sem resposta").build());

        ObjectNode corpo = service.montarCorpoRequisicao(ConsultaIaDTO.builder()
                .pergunta("nova pergunta")
                .historico(historico)
                .build());

        JsonNode contents = corpo.path("contents");
        assertEquals(3, contents.size());
        assertEquals("pergunta v�lida", contents.path(0).path("parts").path(0).path("text").asText());
        assertEquals("resposta v�lida", contents.path(1).path("parts").path(0).path("text").asText());
        assertEquals("nova pergunta", contents.path(2).path("parts").path(0).path("text").asText());
    }

    @Test
    void deveLimitarQuantidadeDeMensagensDoHistorico() {
        List<ConsultaIaDTO.Mensagem> historico = new ArrayList<>();
        for (int i = 0; i < 30; i++) {
            historico.add(ConsultaIaDTO.Mensagem.builder()
                    .papel(i % 2 == 0 ? "user" : "model")
                    .conteudo("mensagem " + i)
                    .build());
        }

        ObjectNode corpo = service.montarCorpoRequisicao(ConsultaIaDTO.builder()
                .pergunta("pergunta atual")
                .historico(historico)
                .build());

        assertTrue(corpo.path("contents").size() <= 13);
    }

    @Test
    void deveExtrairTextoDeTodosOsPartesDaResposta() throws Exception {
        JsonNode resposta = objectMapper.readTree("""
                {"candidates":[{"content":{"parts":[{"text":"Ol�!"},{"text":" Posso ajudar com sua lavoura."}]},"finishReason":"STOP"}]}
                """);

        assertEquals("Ol�! Posso ajudar com sua lavoura.", service.extrairResposta(resposta));
    }

    @Test
    void deveFalharQuandoRespostaForNula() {
        assertThrows(IaIndisponivelException.class, () -> service.extrairResposta(null));
    }

    @Test
    void deveFalharQuandoApiRetornarErro() throws Exception {
        JsonNode resposta = objectMapper.readTree("""
                {"error":{"code":400,"message":"API key not valid."}}
                """);

        IaIndisponivelException ex = assertThrows(IaIndisponivelException.class,
                () -> service.extrairResposta(resposta));
        assertTrue(ex.getMessage().contains("API key not valid."));
    }

    @Test
    void deveFalharQuandoPerguntaForBloqueada() throws Exception {
        JsonNode resposta = objectMapper.readTree("""
                {"promptFeedback":{"blockReason":"SAFETY"}}
                """);

        assertThrows(IaIndisponivelException.class, () -> service.extrairResposta(resposta));
    }

    @Test
    void deveFalharQuandoNaoHouverConteudoGerado() throws Exception {
        JsonNode resposta = objectMapper.readTree("""
                {"candidates":[{"content":{"parts":[]},"finishReason":"SAFETY"}]}
                """);

        IaIndisponivelException ex = assertThrows(IaIndisponivelException.class, () -> service.extrairResposta(resposta));
        assertTrue(ex.getMessage().contains("SAFETY"));
    }

    @Test
    void deveExtrairAlertasValidosDaResposta() {
        String texto = """
                Seu solo est� muito seco.
                ALERTA|SECA|ALTA|Solo com 12% de umidade
                ALERTA|DISPOSITIVO_OFFLINE|MEDIA|ESP32 sem telemetria
                ALERTA|TIPO_INVALIDO|ALTA|Deve ser ignorado
                """;

        List<AssistenteIaService.SugestaoAlerta> alertas = service.extrairAlertas(texto);

        assertEquals(2, alertas.size());
        assertEquals(Alerta.Tipo.SECA, alertas.get(0).tipo());
        assertEquals(Alerta.Severidade.ALTA, alertas.get(0).severidade());
        assertEquals("Solo com 12% de umidade", alertas.get(0).mensagem());
    }

    @Test
    void deveRemoverMarcadoresDeAlertaDaRespostaExibida() {
        assertEquals("Seu solo est� muito seco.", service.removerAlertas("""
                Seu solo est� muito seco.
                ALERTA|SECA|ALTA|Solo com 12% de umidade
                """));
    }

    @Test
    void deveIncluirCapacidadesDeCalculoNasInstrucoes() {
        ObjectNode corpo = service.montarCorpoRequisicao(
                ConsultaIaDTO.builder().pergunta("Quanto de �gua vou gastar?").build());
        String instrucoes = corpo.path("systemInstruction").path("parts").path(0).path("text").asText();

        assertTrue(instrucoes.contains("10.000 litros"));
        assertTrue(instrucoes.contains("ALERTA|<TIPO>|<SEVERIDADE>|<MENSAGEM CURTA>"));
        assertTrue(instrucoes.contains("telemetria"));
    }
}
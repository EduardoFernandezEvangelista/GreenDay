package br.com.senai.greenday;

import br.com.senai.greenday.controller.AssistenteIaController;
import br.com.senai.greenday.dto.ConsultaIaDTO;
import br.com.senai.greenday.dto.RespostaIaDTO;
import br.com.senai.greenday.model.Alerta;
import br.com.senai.greenday.model.HistoricoIa;
import br.com.senai.greenday.model.MemoriaIa;
import br.com.senai.greenday.model.Propriedade;
import br.com.senai.greenday.model.Usuario;
import br.com.senai.greenday.service.AssistenteContextoService;
import br.com.senai.greenday.service.AlertaService;
import br.com.senai.greenday.service.AssistenteIaService;
import br.com.senai.greenday.service.IaAprendizadoService;
import br.com.senai.greenday.service.PropriedadeService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class AssistenteIaControllerTest {

    private AssistenteIaService service;
    private AssistenteContextoService contextoService;
    private PropriedadeService propriedadeService;
    private IaAprendizadoService aprendizadoService;
    private AlertaService alertaService;
    private AssistenteIaController controller;
    private Usuario usuario;
    private ConsultaIaDTO consulta;

    @BeforeEach
    void setUp() {
        service = mock(AssistenteIaService.class);
        contextoService = mock(AssistenteContextoService.class);
        propriedadeService = mock(PropriedadeService.class);
        aprendizadoService = mock(IaAprendizadoService.class);
        alertaService = mock(AlertaService.class);
        controller = new AssistenteIaController(service, contextoService, propriedadeService,
                aprendizadoService, alertaService);
        usuario = Usuario.builder().id(1L).email("walter@greenday.com").build();
        consulta = ConsultaIaDTO.builder().pergunta("Como plantar milho?").build();
        when(aprendizadoService.extrairComandoMemorizar(anyString())).thenReturn(null);
        when(aprendizadoService.contextoAprendizado(any(), anyString())).thenReturn("");
        when(aprendizadoService.registrarTroca(any(), any(), anyString(), anyString(), anyString()))
                .thenReturn(HistoricoIa.builder().id(55L).build());
    }

    @Test
    void deveExigirAutenticacao() {
        ResponseEntity<RespostaIaDTO> resposta = controller.perguntar(consulta, null);

        assertEquals(401, resposta.getStatusCode().value());
        verifyNoInteractions(service, contextoService, propriedadeService, aprendizadoService, alertaService);
    }

    @Test
    void deveDelegarPerguntaComContextoDaPrimeiraFazenda() {
        RespostaIaDTO esperado = RespostaIaDTO.builder()
                .resposta("Plante no início das chuvas.")
                .modelo("gemini-flash-lite-latest")
                .build();
        Propriedade propriedade = Propriedade.builder().id(9L).nome("Fazenda Teste").build();
        when(propriedadeService.listarPorUsuario(1L)).thenReturn(List.of(propriedade));
        when(contextoService.montarContexto(propriedade)).thenReturn("DADOS DA FAZENDA: Fazenda Teste");
        when(service.perguntar(consulta, "DADOS DA FAZENDA: Fazenda Teste")).thenReturn(esperado);
        when(service.removerAlertas(anyString())).thenAnswer(invocacao -> invocacao.getArgument(0));

        ResponseEntity<RespostaIaDTO> resposta = controller.perguntar(consulta, usuario);

        assertEquals(200, resposta.getStatusCode().value());
        assertEquals(esperado, resposta.getBody());
        assertEquals(55L, resposta.getBody().getHistoricoId());
        verify(propriedadeService).listarPorUsuario(1L);
        verify(service).perguntar(consulta, "DADOS DA FAZENDA: Fazenda Teste");
    }

    @Test
    void deveValidarPropriedadeInformadaEAplicarContexto() {
        Propriedade propriedade = Propriedade.builder().id(7L).nome("Sítio Verde").build();
        consulta.setPropriedadeId(7L);
        when(propriedadeService.buscarDoUsuario(7L, usuario)).thenReturn(propriedade);
        when(contextoService.montarContexto(propriedade)).thenReturn("Contexto do Sítio Verde");
        when(service.perguntar(consulta, "Contexto do Sítio Verde"))
                .thenReturn(RespostaIaDTO.builder().resposta("ok").modelo("teste").build());
        when(service.removerAlertas(anyString())).thenAnswer(invocacao -> invocacao.getArgument(0));

        ResponseEntity<RespostaIaDTO> resposta = controller.perguntar(consulta, usuario);

        assertEquals(200, resposta.getStatusCode().value());
        verify(propriedadeService).buscarDoUsuario(7L, usuario);
        verify(propriedadeService, never()).listarPorUsuario(anyLong());
        verify(service).perguntar(consulta, "Contexto do Sítio Verde");
    }

    @Test
    void deveAprenderSemConsultarModeloQuandoUsuarioPedirParaLembrar() {
        ConsultaIaDTO memorizar = ConsultaIaDTO.builder().pergunta("Lembre-se: meu solo é argiloso").build();
        when(aprendizadoService.extrairComandoMemorizar(memorizar.getPergunta())).thenReturn("meu solo é argiloso");
        Propriedade propriedade = Propriedade.builder().id(9L).build();
        when(propriedadeService.listarPorUsuario(1L)).thenReturn(List.of(propriedade));

        ResponseEntity<RespostaIaDTO> resposta = controller.perguntar(memorizar, usuario);

        assertEquals(200, resposta.getStatusCode().value());
        assertEquals("memoria", resposta.getBody().getModelo());
        assertTrue(resposta.getBody().getResposta().contains("meu solo é argiloso"));
        verify(aprendizadoService).guardarMemoria(usuario, 9L, MemoriaIa.Tipo.FATO,
                "meu solo é argiloso", memorizar.getPergunta());
        verifyNoInteractions(service);
    }

    @Test
    void deveRegistrarAlertasSugeridosPelaIa() {
        Propriedade propriedade = Propriedade.builder().id(8L).build();
        consulta.setPropriedadeId(8L);
        when(propriedadeService.buscarDoUsuario(8L, usuario)).thenReturn(propriedade);
        when(contextoService.montarContexto(propriedade)).thenReturn("Contexto");
        when(service.perguntar(consulta, "Contexto")).thenReturn(RespostaIaDTO.builder()
                .resposta("Risco de seca.\nALERTA|SECA|ALTA|Solo muito seco").modelo("teste").build());
        when(service.extrairAlertas(anyString())).thenReturn(List.of(
                new AssistenteIaService.SugestaoAlerta(Alerta.Tipo.SECA, Alerta.Severidade.ALTA, "Solo muito seco")));
        when(service.removerAlertas(anyString())).thenReturn("Risco de seca.");

        ResponseEntity<RespostaIaDTO> resposta = controller.perguntar(consulta, usuario);

        assertEquals("Risco de seca.", resposta.getBody().getResposta());
        assertEquals(List.of("Solo muito seco"), resposta.getBody().getAlertasGerados());
        verify(alertaService).criar(8L, Alerta.Tipo.SECA, Alerta.Severidade.ALTA, "Solo muito seco");
    }
}

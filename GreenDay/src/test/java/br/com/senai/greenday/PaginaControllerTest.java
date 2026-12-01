package br.com.senai.greenday;

import br.com.senai.greenday.controller.PaginaController;
import br.com.senai.greenday.exception.ResourceNotFoundException;
import br.com.senai.greenday.model.Usuario;
import br.com.senai.greenday.service.PropriedadeService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

/** Garante que as páginas operacionais só sejam abertas dentro de uma propriedade válida. */
class PaginaControllerTest {

    private PropriedadeService propriedadeService;
    private PaginaController controller;
    private Usuario usuario;

    @BeforeEach
    void setUp() {
        propriedadeService = mock(PropriedadeService.class);
        controller = new PaginaController(propriedadeService);
        usuario = Usuario.builder().id(1L).email("walter@greenday.com").build();
    }

    @Test
    void deveExigirLoginNasPaginasOperacionais() {
        assertEquals("redirect:/login", controller.culturas(10L, null));
        assertEquals("redirect:/login", controller.sensores(10L, null));
        assertEquals("redirect:/login", controller.clima(10L, null));
    }

    @Test
    void deveVoltarParaPropriedadesQuandoNaoHouverContexto() {
        assertEquals("redirect:/propriedades", controller.culturas(null, usuario));
        assertEquals("redirect:/propriedades", controller.relatorios(null, usuario));
    }

    @Test
    void deveAbrirPaginaQuandoPropriedadePertencerAoUsuario() {
        assertEquals("culturas", controller.culturas(10L, usuario));
        verify(propriedadeService).buscarDoUsuario(10L, usuario);
    }

    @Test
    void deveExigirLoginNoAssistente() {
        assertEquals("redirect:/login", controller.assistente(null));
    }

    @Test
    void deveAbrirAssistenteParaUsuarioLogado() {
        assertEquals("assistente", controller.assistente(usuario));
    }

    @Test
    void deveVoltarParaSelecaoQuandoPropriedadeNaoPertencerAoUsuario() {
        when(propriedadeService.buscarDoUsuario(99L, usuario))
                .thenThrow(new ResourceNotFoundException("Propriedade não encontrada."));

        assertEquals("redirect:/propriedades", controller.sensores(99L, usuario));
    }
}

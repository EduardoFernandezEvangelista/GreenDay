package br.com.senai.greenday;

import br.com.senai.greenday.controller.DashboardController;
import br.com.senai.greenday.exception.ResourceNotFoundException;
import br.com.senai.greenday.model.Usuario;
import br.com.senai.greenday.service.PropriedadeService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

/**
 * Testa as regras de entrada do dashboard.
 *
 * O objetivo desta classe não é testar HTML ou JavaScript. Ela garante que
 * a regra de negócio mais importante desta etapa seja aplicada no backend,
 * independentemente de como o frontend estiver implementado.
 */
class DashboardControllerTest {

    private PropriedadeService propriedadeService;
    private DashboardController controller;
    private Usuario usuario;

    @BeforeEach
    void setUp() {
        propriedadeService = mock(PropriedadeService.class);
        controller = new DashboardController(propriedadeService);
        usuario = Usuario.builder()
                .id(1L)
                .nome("Walter")
                .email("walter@email.com")
                .build();
    }

    @Test
    void deveEnviarUsuarioNaoAutenticadoParaLogin() {
        String resultado = controller.dashboard(10L, null);

        assertEquals("redirect:/login", resultado);
        verifyNoInteractions(propriedadeService);
    }

    @Test
    void deveEnviarUsuarioSemPropriedadeParaSelecao() {
        String resultado = controller.dashboard(null, usuario);

        assertEquals("redirect:/propriedades", resultado);
        verifyNoInteractions(propriedadeService);
    }

    @Test
    void deveAbrirDashboardQuandoPropriedadePertenceAoUsuario() {
        String resultado = controller.dashboard(10L, usuario);

        assertEquals("dashboard", resultado);
        verify(propriedadeService).buscarDoUsuario(10L, usuario);
    }

    @Test
    void deveVoltarParaSelecaoQuandoPropriedadeNaoPertenceAoUsuario() {
        when(propriedadeService.buscarDoUsuario(99L, usuario))
                .thenThrow(new ResourceNotFoundException("Propriedade não encontrada."));

        String resultado = controller.dashboard(99L, usuario);

        assertEquals("redirect:/propriedades", resultado);
        verify(propriedadeService).buscarDoUsuario(99L, usuario);
    }
}

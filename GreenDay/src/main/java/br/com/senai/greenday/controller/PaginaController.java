package br.com.senai.greenday.controller;

import br.com.senai.greenday.exception.ResourceNotFoundException;
import br.com.senai.greenday.model.Usuario;
import br.com.senai.greenday.service.PropriedadeService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
@RequiredArgsConstructor
public class PaginaController {

    private final PropriedadeService propriedadeService;

    /**
     * Página de seleção e gerenciamento das propriedades do usuário.
     *
     * Depois do login, esta página é o ponto de entrada da área autenticada.
     * Nenhuma propriedade é escolhida automaticamente aqui: a escolha deve
     * ser explícita pelo usuário para definir o contexto das próximas páginas.
     */
    @GetMapping("/propriedades")
    public String propriedades(@AuthenticationPrincipal Usuario usuario) {
        if (usuario == null) {
            return "redirect:/login";
        }

        return "propriedades";
    }

    /**
     * O assistente de IA responde dúvidas gerais de agricultura e não depende
     * de uma fazenda selecionada, por isso é uma página global como propriedades.
     */
    @GetMapping("/assistente")
    public String assistente(@AuthenticationPrincipal Usuario usuario) {
        if (usuario == null) {
            return "redirect:/login";
        }

        return "assistente";
    }

    /**
     * Todas as páginas que exibem dados operacionais trabalham dentro de uma
     * propriedade específica. Por isso, a propriedade selecionada vem na URL
     * e é validada no servidor antes que a página seja renderizada.
     */
    @GetMapping("/culturas")
    public String culturas(@RequestParam(required = false) Long propriedadeId,
                           @AuthenticationPrincipal Usuario usuario) {
        return paginaComPropriedade("culturas", propriedadeId, usuario);
    }

    @GetMapping("/sensores")
    public String sensores(@RequestParam(required = false) Long propriedadeId,
                           @AuthenticationPrincipal Usuario usuario) {
        return paginaComPropriedade("sensores", propriedadeId, usuario);
    }

    @GetMapping("/clima")
    public String clima(@RequestParam(required = false) Long propriedadeId,
                        @AuthenticationPrincipal Usuario usuario) {
        return paginaComPropriedade("clima", propriedadeId, usuario);
    }

    @GetMapping("/alertas")
    public String alertas(@RequestParam(required = false) Long propriedadeId,
                          @AuthenticationPrincipal Usuario usuario) {
        return paginaComPropriedade("alertas", propriedadeId, usuario);
    }

    @GetMapping("/irrigacao")
    public String irrigacao(@RequestParam(required = false) Long propriedadeId,
                            @AuthenticationPrincipal Usuario usuario) {
        return paginaComPropriedade("irrigacao", propriedadeId, usuario);
    }

    @GetMapping("/relatorios")
    public String relatorios(@RequestParam(required = false) Long propriedadeId,
                             @AuthenticationPrincipal Usuario usuario) {
        return paginaComPropriedade("relatorios", propriedadeId, usuario);
    }

    /**
     * Centraliza a regra de entrada das páginas dependentes de propriedade.
     *
     * Há três situações possíveis:
     * - usuário não autenticado: volta ao login;
     * - sem propriedade selecionada: volta à tela de propriedades;
     * - propriedade inexistente ou pertencente a outro usuário: também volta
     *   à seleção, sem revelar qual propriedade foi informada.
     */
    private String paginaComPropriedade(String pagina, Long propriedadeId, Usuario usuario) {
        if (usuario == null) {
            return "redirect:/login";
        }

        if (propriedadeId == null) {
            return "redirect:/propriedades";
        }

        try {
            propriedadeService.buscarDoUsuario(propriedadeId, usuario);
            return pagina;
        } catch (ResourceNotFoundException e) {
            return "redirect:/propriedades";
        }
    }
}

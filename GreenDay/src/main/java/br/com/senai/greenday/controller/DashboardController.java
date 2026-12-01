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
public class DashboardController {

    private final PropriedadeService propriedadeService;

    /**
     * Exibe o dashboard da propriedade selecionada pelo produtor.
     *
     * Regra de negócio:
     * 1. O usuário precisa estar autenticado.
     * 2. O dashboard precisa receber o ID de uma propriedade.
     * 3. A propriedade deve pertencer ao usuário autenticado.
     *
     * Dessa forma, o dashboard não funciona como uma página genérica
     * que escolhe uma propriedade automaticamente. Ele sempre representa
     * uma propriedade específica escolhida pelo usuário.
     */
    @GetMapping("/dashboard")
    public String dashboard(
            @RequestParam(required = false) Long propriedadeId,
            @AuthenticationPrincipal Usuario usuario) {

        // Sem usuário autenticado, o fluxo correto é voltar para o login.
        if (usuario == null) {
            return "redirect:/login";
        }

        // Sem uma propriedade selecionada, o usuário deve passar pela
        // tela de seleção antes de acessar qualquer dashboard.
        if (propriedadeId == null) {
            return "redirect:/propriedades";
        }

        // Além de validar a existência da propriedade, este método garante
        // que ela pertence ao usuário autenticado. Isso evita que o usuário
        // tente abrir o dashboard de outra propriedade alterando o ID na URL.
        try {
            propriedadeService.buscarDoUsuario(propriedadeId, usuario);
        } catch (ResourceNotFoundException e) {
            // Para o fluxo da aplicação, uma propriedade inválida ou que não
            // pertence ao usuário deve levá-lo de volta à seleção.
            return "redirect:/propriedades";
        }

        return "dashboard";
    }
}

package br.com.senai.greenday.controller;

import br.com.senai.greenday.model.Role;
import br.com.senai.greenday.service.UsuarioService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import br.com.senai.greenday.model.Usuario;

@Controller
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
/**
 * Expõe as operações administrativas de consulta, edição e exclusão de usuários.
 */
public class UsuarioAdminController {

    private final UsuarioService usuarioService;

    @GetMapping("/usuarios")
    public String listar(
            @AuthenticationPrincipal Usuario administrador,
            Model model) {

        model.addAttribute("usuarios", usuarioService.listarTodos());
        model.addAttribute("administradorId", administrador != null ? administrador.getId() : null);
        return "usuarios";
    }

    @GetMapping("/usuarios/editar/{id}")
    public String editar(
            @PathVariable Long id,
            @AuthenticationPrincipal Usuario administrador,
            Model model) {
        model.addAttribute("usuario", usuarioService.buscarPorId(id));
        model.addAttribute("roles", Role.values());
        model.addAttribute("administradorId", administrador != null ? administrador.getId() : null);
        return "usuario-form";
    }

    @PostMapping("/usuarios/salvar")
    public String salvar(
            @RequestParam Long id,
            @RequestParam String nome,
            @RequestParam(required = false) String telefone,
            @RequestParam Role role,
            @AuthenticationPrincipal Usuario administrador,
            RedirectAttributes redirectAttributes) {

        try {
            usuarioService.atualizarAdmin(id, nome, telefone, role, administrador);
            redirectAttributes.addFlashAttribute("sucesso", "Usuário atualizado com sucesso!");
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("erro", ex.getMessage());
        }
        return "redirect:/usuarios";
    }

    @PostMapping("/usuarios/desativar/{id}")
    public String desativar(
            @PathVariable Long id,
            @AuthenticationPrincipal Usuario administrador,
            RedirectAttributes redirectAttributes) {
        try {
            usuarioService.desativar(id, administrador);
            redirectAttributes.addFlashAttribute("sucesso", "Usuário desativado com sucesso!");
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("erro", ex.getMessage());
        }
        return "redirect:/usuarios";
    }

    @PostMapping("/usuarios/ativar/{id}")
    public String ativar(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        usuarioService.ativar(id);
        redirectAttributes.addFlashAttribute("sucesso", "Usuário ativado com sucesso!");
        return "redirect:/usuarios";
    }

    @PostMapping("/usuarios/excluir/{id}")
    public String excluir(
            @PathVariable Long id,
            @AuthenticationPrincipal Usuario administrador,
            RedirectAttributes redirectAttributes) {

        try {
            usuarioService.excluirPermanentemente(id, administrador);
            redirectAttributes.addFlashAttribute("sucesso", "Usuário excluído permanentemente.");
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("erro", ex.getMessage());
        }
        return "redirect:/usuarios";
    }
}

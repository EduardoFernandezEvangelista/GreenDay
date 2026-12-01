package br.com.senai.greenday.controller;

import br.com.senai.greenday.dto.CadastroDTO;
import br.com.senai.greenday.dto.UsuarioDTO;
import br.com.senai.greenday.model.Usuario;
import br.com.senai.greenday.service.UsuarioService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/usuarios")
@RequiredArgsConstructor
/**
 * Expõe operações de usuário para o frontend autenticado.
 */
public class UsuarioController {

    private final UsuarioService usuarioService;

    @PreAuthorize("isAuthenticated()")
    @GetMapping("/me")
    public ResponseEntity<UsuarioDTO> meuPerfil(@AuthenticationPrincipal Usuario usuario) {
        return ResponseEntity.ok(UsuarioDTO.fromEntity(usuario));
    }

    @PreAuthorize("isAuthenticated()")
    @PutMapping("/me")
    public ResponseEntity<UsuarioDTO> atualizarPerfil(@AuthenticationPrincipal Usuario usuario,
                                                        @Valid @RequestBody CadastroDTO dto) {
        Usuario atualizado = usuarioService.atualizar(usuario.getId(), dto);
        return ResponseEntity.ok(UsuarioDTO.fromEntity(atualizado));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/admin/todos")
    public ResponseEntity<List<UsuarioDTO>> listarTodos() {
        List<UsuarioDTO> usuarios = usuarioService.listarTodos().stream()
                .map(UsuarioDTO::fromEntity)
                .toList();
        return ResponseEntity.ok(usuarios);
    }

    @PreAuthorize("hasRole('ADMIN')")
    @DeleteMapping("/admin/{id}")
    public ResponseEntity<Void> excluirPermanentemente(
            @PathVariable Long id,
            @AuthenticationPrincipal Usuario administrador) {

        usuarioService.excluirPermanentemente(id, administrador);
        return ResponseEntity.noContent().build();
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PutMapping("/admin/{id}/ativar")
    public ResponseEntity<Void> ativar(@PathVariable Long id) {
        usuarioService.ativar(id);
        return ResponseEntity.noContent().build();
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PutMapping("/admin/{id}/desativar")
    public ResponseEntity<Void> desativar(
            @PathVariable Long id,
            @AuthenticationPrincipal Usuario administrador) {
        usuarioService.desativar(id, administrador);
        return ResponseEntity.noContent().build();
    }
}

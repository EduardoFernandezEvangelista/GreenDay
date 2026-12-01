package br.com.senai.greenday.controller;

import br.com.senai.greenday.model.Alerta;
import br.com.senai.greenday.model.Usuario;
import br.com.senai.greenday.service.AlertaService;
import br.com.senai.greenday.service.PropriedadeService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/propriedades/{propriedadeId}/alertas")
@RequiredArgsConstructor
/**
 * Expõe consulta e atualização do estado dos alertas da propriedade.
 */
public class AlertaController {

    private final AlertaService alertaService;
    private final PropriedadeService propriedadeService;

    @GetMapping
    public ResponseEntity<List<Alerta>> listar(
            @PathVariable Long propriedadeId,
            @AuthenticationPrincipal Usuario usuario) {

        if (usuario == null) {
            return ResponseEntity.status(401).build();
        }

        propriedadeService.buscarDoUsuario(propriedadeId, usuario);
        return ResponseEntity.ok(alertaService.listarPorPropriedade(propriedadeId));
    }

    @GetMapping("/nao-lidos")
    public ResponseEntity<List<Alerta>> naoLidos(
            @PathVariable Long propriedadeId,
            @AuthenticationPrincipal Usuario usuario) {

        if (usuario == null) {
            return ResponseEntity.status(401).build();
        }

        propriedadeService.buscarDoUsuario(propriedadeId, usuario);
        return ResponseEntity.ok(alertaService.listarNaoLidos(propriedadeId));
    }

    @PatchMapping("/{id}/marcar-lido")
    public ResponseEntity<Alerta> marcarLido(
            @PathVariable Long propriedadeId,
            @PathVariable Long id,
            @AuthenticationPrincipal Usuario usuario) {

        if (usuario == null) {
            return ResponseEntity.status(401).build();
        }

        propriedadeService.buscarDoUsuario(propriedadeId, usuario);
        return ResponseEntity.ok(alertaService.marcarComoLido(propriedadeId, id));
    }
}

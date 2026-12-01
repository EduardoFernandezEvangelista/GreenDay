package br.com.senai.greenday.controller;

import br.com.senai.greenday.dto.CulturaDTO;
import br.com.senai.greenday.dto.CulturaEntradaDTO;
import br.com.senai.greenday.model.Usuario;
import br.com.senai.greenday.service.CulturaService;
import br.com.senai.greenday.service.PropriedadeService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/propriedades/{propriedadeId}/culturas")
@RequiredArgsConstructor
/**
 * Expõe o CRUD da cultura dentro da propriedade selecionada.
 */
public class CulturaController {

    private final CulturaService culturaService;
    private final PropriedadeService propriedadeService;

    @PostMapping
    public ResponseEntity<CulturaDTO> criar(
            @PathVariable Long propriedadeId,
            @RequestBody CulturaEntradaDTO dados,
            @AuthenticationPrincipal Usuario usuario) {

        if (usuario == null) {
            return ResponseEntity.status(401).build();
        }

        propriedadeService.buscarDoUsuario(propriedadeId, usuario);
        return ResponseEntity.ok(CulturaDTO.fromEntity(culturaService.criar(propriedadeId, dados)));
    }

    @GetMapping
    public ResponseEntity<List<CulturaDTO>> listar(
            @PathVariable Long propriedadeId,
            @AuthenticationPrincipal Usuario usuario) {

        if (usuario == null) {
            return ResponseEntity.status(401).build();
        }

        propriedadeService.buscarDoUsuario(propriedadeId, usuario);
        List<CulturaDTO> culturas = culturaService.listarPorPropriedade(propriedadeId).stream()
                .map(CulturaDTO::fromEntity)
                .toList();
        return ResponseEntity.ok(culturas);
    }

    @PutMapping("/{id}")
    public ResponseEntity<CulturaDTO> atualizar(
            @PathVariable Long propriedadeId,
            @PathVariable Long id,
            @RequestBody CulturaEntradaDTO dados,
            @AuthenticationPrincipal Usuario usuario) {

        if (usuario == null) {
            return ResponseEntity.status(401).build();
        }

        propriedadeService.buscarDoUsuario(propriedadeId, usuario);
        return ResponseEntity.ok(CulturaDTO.fromEntity(culturaService.atualizar(propriedadeId, id, dados)));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> excluir(
            @PathVariable Long propriedadeId,
            @PathVariable Long id,
            @AuthenticationPrincipal Usuario usuario) {

        if (usuario == null) {
            return ResponseEntity.status(401).build();
        }

        propriedadeService.buscarDoUsuario(propriedadeId, usuario);
        culturaService.excluir(propriedadeId, id);
        return ResponseEntity.noContent().build();
    }
}

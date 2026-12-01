package br.com.senai.greenday.controller;

import br.com.senai.greenday.dto.IrrigacaoDTO;
import br.com.senai.greenday.dto.IrrigacaoEntradaDTO;
import br.com.senai.greenday.dto.SugestaoIrrigacaoDTO;
import br.com.senai.greenday.model.Usuario;
import br.com.senai.greenday.service.IrrigacaoAutomaticaService;
import br.com.senai.greenday.service.IrrigacaoService;
import br.com.senai.greenday.service.IrrigacaoSugestaoService;
import br.com.senai.greenday.service.PropriedadeService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/propriedades/{propriedadeId}/irrigacoes")
@RequiredArgsConstructor
/**
 * Expõe as operações de consulta e controle da irrigação dentro da propriedade ativa.
 */
public class IrrigacaoController {

    private final IrrigacaoService irrigacaoService;
    private final PropriedadeService propriedadeService;
    private final IrrigacaoSugestaoService sugestaoService;
    private final IrrigacaoAutomaticaService irrigacaoAutomaticaService;

    @PostMapping
    public ResponseEntity<IrrigacaoDTO> agendar(
            @PathVariable Long propriedadeId,
            @RequestBody IrrigacaoEntradaDTO dados,
            @AuthenticationPrincipal Usuario usuario) {

        if (usuario == null) {
            return ResponseEntity.status(401).build();
        }

        propriedadeService.buscarDoUsuario(propriedadeId, usuario);
        return ResponseEntity.ok(IrrigacaoDTO.fromEntity(irrigacaoService.agendar(propriedadeId, dados)));
    }

    /** Sugere uma lâmina em mm a partir da cultura, do solo, do clima e da IA. */
    @PostMapping("/sugestao")
    public ResponseEntity<SugestaoIrrigacaoDTO> sugerir(
            @PathVariable Long propriedadeId,
            @RequestBody Map<String, Long> corpo,
            @AuthenticationPrincipal Usuario usuario) {

        if (usuario == null) return ResponseEntity.status(401).build();
        propriedadeService.buscarDoUsuario(propriedadeId, usuario);
        Long culturaId = corpo == null ? null : corpo.get("culturaId");
        return ResponseEntity.ok(sugestaoService.sugerir(propriedadeId, culturaId));
    }

    /** Executa imediatamente a rotina que agenda e inicia irrigações automáticas. */
    @PostMapping("/auto/executar")
    public ResponseEntity<Void> executarAutomatico(
            @PathVariable Long propriedadeId,
            @AuthenticationPrincipal Usuario usuario) {

        if (usuario == null) return ResponseEntity.status(401).build();
        propriedadeService.buscarDoUsuario(propriedadeId, usuario);
        irrigacaoAutomaticaService.processarPropriedade(propriedadeId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping
    public ResponseEntity<List<IrrigacaoDTO>> listar(
            @PathVariable Long propriedadeId,
            @AuthenticationPrincipal Usuario usuario) {

        if (usuario == null) {
            return ResponseEntity.status(401).build();
        }

        propriedadeService.buscarDoUsuario(propriedadeId, usuario);
        return ResponseEntity.ok(irrigacaoService.listarPorPropriedade(propriedadeId)
                .stream().map(IrrigacaoDTO::fromEntity).toList());
    }

    @PatchMapping("/{id}/iniciar")
    public ResponseEntity<IrrigacaoDTO> iniciar(
            @PathVariable Long propriedadeId,
            @PathVariable Long id,
            @AuthenticationPrincipal Usuario usuario) {

        if (usuario == null) return ResponseEntity.status(401).build();
        propriedadeService.buscarDoUsuario(propriedadeId, usuario);
        return ResponseEntity.ok(IrrigacaoDTO.fromEntity(irrigacaoService.iniciar(propriedadeId, id)));
    }

    @PatchMapping("/{id}/concluir")
    public ResponseEntity<IrrigacaoDTO> concluir(
            @PathVariable Long propriedadeId,
            @PathVariable Long id,
            @RequestBody Map<String, Double> corpo,
            @AuthenticationPrincipal Usuario usuario) {

        if (usuario == null) return ResponseEntity.status(401).build();
        propriedadeService.buscarDoUsuario(propriedadeId, usuario);
        return ResponseEntity.ok(IrrigacaoDTO.fromEntity(
                irrigacaoService.concluir(propriedadeId, id, corpo.get("volumeLitros"))));
    }

    @PatchMapping("/{id}/cancelar")
    public ResponseEntity<IrrigacaoDTO> cancelar(
            @PathVariable Long propriedadeId,
            @PathVariable Long id,
            @AuthenticationPrincipal Usuario usuario) {

        if (usuario == null) return ResponseEntity.status(401).build();
        propriedadeService.buscarDoUsuario(propriedadeId, usuario);
        return ResponseEntity.ok(IrrigacaoDTO.fromEntity(irrigacaoService.cancelar(propriedadeId, id)));
    }
}

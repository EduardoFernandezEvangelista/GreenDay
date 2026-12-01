package br.com.senai.greenday.controller;

import br.com.senai.greenday.dto.IaSugestaoDTO;
import br.com.senai.greenday.model.Recomendacao;
import br.com.senai.greenday.model.Usuario;
import br.com.senai.greenday.service.IaSugestaoService;
import br.com.senai.greenday.service.PropriedadeService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Sugestões proativas da IA e histórico de sugestões salvas na propriedade. */
@RestController
@RequestMapping("/api/propriedades/{propriedadeId}/ia")
@RequiredArgsConstructor
public class IaSugestaoController {

    private final IaSugestaoService iaSugestaoService;
    private final PropriedadeService propriedadeService;

    @PostMapping("/sugestoes")
    public ResponseEntity<List<IaSugestaoDTO>> gerar(
            @PathVariable Long propriedadeId,
            @AuthenticationPrincipal Usuario usuario) {

        if (usuario == null) return ResponseEntity.status(401).build();
        propriedadeService.buscarDoUsuario(propriedadeId, usuario);
        return ResponseEntity.ok(iaSugestaoService.gerarESalvar(propriedadeId, usuario));
    }

    @GetMapping("/sugestoes")
    public ResponseEntity<List<Recomendacao>> listar(
            @PathVariable Long propriedadeId,
            @AuthenticationPrincipal Usuario usuario) {

        if (usuario == null) return ResponseEntity.status(401).build();
        propriedadeService.buscarDoUsuario(propriedadeId, usuario);
        return ResponseEntity.ok(iaSugestaoService.listarSalvas(propriedadeId));
    }
}

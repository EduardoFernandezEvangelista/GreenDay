package br.com.senai.greenday.controller;

import br.com.senai.greenday.dto.CatalogoCulturaDTO;
import br.com.senai.greenday.model.Usuario;
import br.com.senai.greenday.service.CatalogoCulturaService;
import br.com.senai.greenday.service.CulturaPesquisaIaService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** Endpoints do catálogo técnico usado pelos formulários e recomendações regionais. */
@RestController
@RequestMapping("/api/catalogo/culturas")
@RequiredArgsConstructor
public class CatalogoCulturaController {

    private final CatalogoCulturaService service;
    private final CulturaPesquisaIaService pesquisaIaService;

    @GetMapping
    public ResponseEntity<List<CatalogoCulturaDTO>> listar(
            @RequestParam(required = false) String uf,
            @AuthenticationPrincipal Usuario usuario) {

        if (usuario == null) {
            return ResponseEntity.status(401).build();
        }

        return ResponseEntity.ok(service.listarPorUf(uf).stream()
                .map(CatalogoCulturaDTO::fromEntity)
                .toList());
    }

    /** A IA pesquisa uma cultura digitada que ainda não existe no catálogo. */
    @PostMapping("/pesquisar")
    public ResponseEntity<CatalogoCulturaDTO> pesquisar(
            @RequestBody Map<String, String> corpo,
            @AuthenticationPrincipal Usuario usuario) {

        if (usuario == null) {
            return ResponseEntity.status(401).build();
        }
        String nome = corpo == null ? null : corpo.get("nome");
        return ResponseEntity.ok(pesquisaIaService.pesquisar(nome));
    }

    /** Salva a cultura pesquisada para que possa ser selecionada no cadastro da plantação. */
    @PostMapping("/adicionar")
    public ResponseEntity<CatalogoCulturaDTO> adicionar(
            @RequestBody CatalogoCulturaDTO dados,
            @AuthenticationPrincipal Usuario usuario) {

        if (usuario == null) {
            return ResponseEntity.status(401).build();
        }
        return ResponseEntity.ok(pesquisaIaService.adicionarAoCatalogo(dados));
    }
}

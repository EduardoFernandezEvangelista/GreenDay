package br.com.senai.greenday.controller;

import br.com.senai.greenday.dto.LocalizacaoDTO;
import br.com.senai.greenday.model.Usuario;
import br.com.senai.greenday.service.LocalizacaoService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/** Endpoint usado pelo formulário de propriedade para preencher localização a partir do CEP. */
@RestController
@RequestMapping("/api/localizacao")
@RequiredArgsConstructor
public class LocalizacaoController {

    private final LocalizacaoService localizacaoService;

    @GetMapping("/cep/{cep}")
    public ResponseEntity<LocalizacaoDTO> consultarCep(
            @PathVariable String cep,
            @AuthenticationPrincipal Usuario usuario) {

        if (usuario == null) {
            return ResponseEntity.status(401).build();
        }

        return ResponseEntity.ok(localizacaoService.consultarCep(cep));
    }
}

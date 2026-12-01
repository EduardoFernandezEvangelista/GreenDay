package br.com.senai.greenday.controller;

import br.com.senai.greenday.dto.ClimaDTO;
import br.com.senai.greenday.model.Clima;
import br.com.senai.greenday.model.Propriedade;
import br.com.senai.greenday.model.Usuario;
import br.com.senai.greenday.service.ApiMeteorologicaService;
import br.com.senai.greenday.service.ClimaService;
import br.com.senai.greenday.service.PropriedadeService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * API responsável pelas informações meteorológicas da propriedade ativa.
 *
 * <p>Todas as operações exigem o usuário autenticado e validam que a propriedade
 * solicitada pertence a ele. Isso mantém o clima isolado por fazenda.</p>
 */
@RestController
@RequestMapping("/api/propriedades/{propriedadeId}/clima")
@RequiredArgsConstructor
public class ClimaController {

    private final ClimaService climaService;
    private final ApiMeteorologicaService apiMeteorologicaService;
    private final PropriedadeService propriedadeService;

    /** Retorna a condição meteorológica atual da propriedade selecionada. */
    @GetMapping("/atual")
    public ResponseEntity<ClimaDTO> atual(
            @PathVariable Long propriedadeId,
            @AuthenticationPrincipal Usuario usuario) {

        if (usuario == null) {
            return ResponseEntity.status(401).build();
        }

        Propriedade propriedade = propriedadeService.buscarDoUsuario(propriedadeId, usuario);
        Clima clima = apiMeteorologicaService.obterAtualizado(propriedade);

        if (clima == null) {
            return ResponseEntity.notFound().build();
        }

        return ResponseEntity.ok(ClimaDTO.fromEntity(clima));
    }

    /** Retorna apenas o histórico pertencente à propriedade informada. */
    @GetMapping("/historico")
    public ResponseEntity<List<ClimaDTO>> historico(
            @PathVariable Long propriedadeId,
            @AuthenticationPrincipal Usuario usuario) {

        if (usuario == null) {
            return ResponseEntity.status(401).build();
        }

        propriedadeService.buscarDoUsuario(propriedadeId, usuario);

        List<ClimaDTO> historico = climaService.historico(propriedadeId)
                .stream()
                .map(ClimaDTO::fromEntity)
                .toList();

        return ResponseEntity.ok(historico);
    }

    /**
     * Força a atualização meteorológica da propriedade, ignorando temporariamente
     * o cache de dez minutos utilizado pelo dashboard.
     */
    @PostMapping("/atualizar")
    public ResponseEntity<ClimaDTO> atualizarViaApiExterna(
            @PathVariable Long propriedadeId,
            @AuthenticationPrincipal Usuario usuario) {

        if (usuario == null) {
            return ResponseEntity.status(401).build();
        }

        Propriedade propriedade = propriedadeService.buscarDoUsuario(propriedadeId, usuario);
        Clima clima = apiMeteorologicaService.buscarEArmazenarClimaAtual(propriedade);

        return ResponseEntity.ok(ClimaDTO.fromEntity(clima));
    }
}

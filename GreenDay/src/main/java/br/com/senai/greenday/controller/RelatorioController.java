package br.com.senai.greenday.controller;

import br.com.senai.greenday.model.Recomendacao;
import br.com.senai.greenday.model.Usuario;
import br.com.senai.greenday.service.PropriedadeService;
import br.com.senai.greenday.service.RecomendacaoService;
import br.com.senai.greenday.service.RelatorioExcelService;
import br.com.senai.greenday.service.RelatorioService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/propriedades/{propriedadeId}/relatorios")
@RequiredArgsConstructor
/**
 * Expõe dados consolidados e recomendações para a área de relatórios.
 */
public class RelatorioController {

    private final RelatorioService relatorioService;
    private final RelatorioExcelService relatorioExcelService;
    private final RecomendacaoService recomendacaoService;
    private final PropriedadeService propriedadeService;

    @GetMapping("/resumo")
    public ResponseEntity<Map<String, Object>> resumo(
            @PathVariable Long propriedadeId,
            @AuthenticationPrincipal Usuario usuario) {

        if (usuario == null) {
            return ResponseEntity.status(401).build();
        }

        propriedadeService.buscarDoUsuario(propriedadeId, usuario);
        return ResponseEntity.ok(relatorioService.gerarResumoPropriedade(propriedadeId));
    }

    /** Gera o relatório em Excel do período escolhido (DIARIO, SEMANAL ou MENSAL). */
    @GetMapping("/excel")
    public ResponseEntity<byte[]> excel(
            @PathVariable Long propriedadeId,
            @RequestParam(defaultValue = "SEMANAL") String periodo,
            @AuthenticationPrincipal Usuario usuario) {

        if (usuario == null) {
            return ResponseEntity.status(401).build();
        }
        propriedadeService.buscarDoUsuario(propriedadeId, usuario);

        byte[] arquivo = relatorioExcelService.gerar(propriedadeId, periodo);
        String nomePeriodo = RelatorioExcelService.Periodo.from(periodo).name().toLowerCase();
        String nomeArquivo = "relatorio-greenday-" + nomePeriodo + ".xlsx";
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + nomeArquivo + "\"")
                .contentType(MediaType.parseMediaType(
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(arquivo);
    }

    @GetMapping("/recomendacoes")
    public ResponseEntity<List<Recomendacao>> recomendacoes(
            @PathVariable Long propriedadeId,
            @AuthenticationPrincipal Usuario usuario) {

        if (usuario == null) {
            return ResponseEntity.status(401).build();
        }

        propriedadeService.buscarDoUsuario(propriedadeId, usuario);
        return ResponseEntity.ok(recomendacaoService.gerarParaPropriedade(propriedadeId));
    }
}

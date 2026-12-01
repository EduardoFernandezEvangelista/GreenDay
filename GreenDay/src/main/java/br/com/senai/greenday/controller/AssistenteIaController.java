package br.com.senai.greenday.controller;

import br.com.senai.greenday.dto.ConsultaIaDTO;
import br.com.senai.greenday.dto.IaAprendizadoDTO;
import br.com.senai.greenday.dto.RespostaIaDTO;
import br.com.senai.greenday.model.HistoricoIa;
import br.com.senai.greenday.model.MemoriaIa;
import br.com.senai.greenday.model.Propriedade;
import br.com.senai.greenday.model.Usuario;
import br.com.senai.greenday.service.AssistenteContextoService;
import br.com.senai.greenday.service.AlertaService;
import br.com.senai.greenday.service.AssistenteIaService;
import br.com.senai.greenday.service.IaAprendizadoService;
import br.com.senai.greenday.service.PropriedadeService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.List;

@RestController
@RequestMapping("/api/ia")
@RequiredArgsConstructor
public class AssistenteIaController {

    private final AssistenteIaService assistenteIaService;
    private final AssistenteContextoService assistenteContextoService;
    private final PropriedadeService propriedadeService;
    private final IaAprendizadoService aprendizadoService;
    private final AlertaService alertaService;

    @PostMapping("/perguntar")
    public ResponseEntity<RespostaIaDTO> perguntar(@Valid @RequestBody ConsultaIaDTO consulta,
                                                    @AuthenticationPrincipal Usuario usuario) {
        if (usuario == null) {
            return ResponseEntity.status(401).build();
        }

        Propriedade propriedade = propriedadeSelecionada(consulta.getPropriedadeId(), usuario);
        Long propriedadeId = propriedade == null ? null : propriedade.getId();

        String paraMemorizar = aprendizadoService.extrairComandoMemorizar(consulta.getPergunta());
        if (paraMemorizar != null) {
            aprendizadoService.guardarMemoria(usuario, propriedadeId, MemoriaIa.Tipo.FATO,
                    paraMemorizar, consulta.getPergunta());
            return ResponseEntity.ok(RespostaIaDTO.builder()
                    .resposta("Anotado! Vou lembrar disso nas próximas conversas: " + paraMemorizar)
                    .modelo("memoria")
                    .build());
        }

        String contexto = assistenteContextoService.montarContexto(propriedade);
        String aprendizado = aprendizadoService.contextoAprendizado(usuario, consulta.getPergunta());
        if (aprendizado != null && !aprendizado.isBlank()) {
            contexto = contexto.isBlank() ? aprendizado : contexto + "\n\n" + aprendizado;
        }

        RespostaIaDTO resposta = assistenteIaService.perguntar(consulta, contexto);
        List<String> alertasCriados = new ArrayList<>();
        if (propriedadeId != null) {
            for (AssistenteIaService.SugestaoAlerta sugestao
                    : assistenteIaService.extrairAlertas(resposta.getResposta())) {
                alertaService.criar(propriedadeId, sugestao.tipo(), sugestao.severidade(), sugestao.mensagem());
                alertasCriados.add(sugestao.mensagem());
            }
        }
        resposta.setResposta(assistenteIaService.removerAlertas(resposta.getResposta()));
        resposta.setAlertasGerados(alertasCriados);
        HistoricoIa troca = aprendizadoService.registrarTroca(usuario, propriedadeId,
                consulta.getPergunta(), resposta.getResposta(), resposta.getModelo());
        resposta.setHistoricoId(troca.getId());
        return ResponseEntity.ok(resposta);
    }

    @GetMapping("/memorias")
    public ResponseEntity<List<IaAprendizadoDTO.Memoria>> memorias(@AuthenticationPrincipal Usuario usuario) {
        if (usuario == null) return ResponseEntity.status(401).build();
        return ResponseEntity.ok(aprendizadoService.listarMemorias(usuario));
    }

    @PostMapping("/memorias")
    public ResponseEntity<IaAprendizadoDTO.Memoria> guardarMemoria(
            @Valid @RequestBody IaAprendizadoDTO.NovaMemoria dados,
            @AuthenticationPrincipal Usuario usuario) {
        if (usuario == null) return ResponseEntity.status(401).build();
        MemoriaIa.Tipo tipo = MemoriaIa.Tipo.FATO;
        if (dados.getTipo() != null && !dados.getTipo().isBlank()) {
            try {
                tipo = MemoriaIa.Tipo.valueOf(dados.getTipo().trim().toUpperCase());
            } catch (IllegalArgumentException ignorado) {
                tipo = MemoriaIa.Tipo.FATO;
            }
        }
        MemoriaIa memoria = aprendizadoService.guardarMemoria(usuario, null, tipo, dados.getConteudo(), null);
        return ResponseEntity.ok(IaAprendizadoDTO.Memoria.fromEntity(memoria));
    }

    @DeleteMapping("/memorias/{id}")
    public ResponseEntity<Void> excluirMemoria(@PathVariable Long id,
                                               @AuthenticationPrincipal Usuario usuario) {
        if (usuario == null) return ResponseEntity.status(401).build();
        aprendizadoService.excluirMemoria(usuario, id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/historico")
    public ResponseEntity<List<IaAprendizadoDTO.Historico>> historico(@AuthenticationPrincipal Usuario usuario) {
        if (usuario == null) return ResponseEntity.status(401).build();
        return ResponseEntity.ok(aprendizadoService.listarHistorico(usuario));
    }

    @PostMapping("/historico/{id}/feedback")
    public ResponseEntity<IaAprendizadoDTO.Historico> feedback(@PathVariable Long id,
                                                               @RequestBody IaAprendizadoDTO.Feedback dados,
                                                               @AuthenticationPrincipal Usuario usuario) {
        if (usuario == null) return ResponseEntity.status(401).build();
        HistoricoIa.Avaliacao avaliacao = "NEGATIVA".equalsIgnoreCase(dados.getAvaliacao())
                ? HistoricoIa.Avaliacao.NEGATIVA : HistoricoIa.Avaliacao.POSITIVA;
        HistoricoIa item = aprendizadoService.registrarFeedback(usuario, id, avaliacao, dados.getCorrecao());
        return ResponseEntity.ok(IaAprendizadoDTO.Historico.fromEntity(item));
    }

    private Propriedade propriedadeSelecionada(Long propriedadeId, Usuario usuario) {
        if (propriedadeId != null) {
            return propriedadeService.buscarDoUsuario(propriedadeId, usuario);
        }
        List<Propriedade> propriedades = propriedadeService.listarPorUsuario(usuario.getId());
        return propriedades.isEmpty() ? null : propriedades.get(0);
    }
}

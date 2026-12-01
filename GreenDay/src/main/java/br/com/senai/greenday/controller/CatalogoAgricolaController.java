package br.com.senai.greenday.controller;

import br.com.senai.greenday.exception.ResourceNotFoundException;
import br.com.senai.greenday.model.Praga;
import br.com.senai.greenday.model.RegiaoAgricola;
import br.com.senai.greenday.model.ZoneamentoAgricola;
import br.com.senai.greenday.service.PragaService;
import br.com.senai.greenday.service.RegiaoAgricolaService;
import br.com.senai.greenday.service.ZoneamentoAgricolaService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Arrays;
import java.util.List;

@RestController
@RequestMapping("/api/catalogo")
@RequiredArgsConstructor
public class CatalogoAgricolaController {

    private final PragaService pragaService;
    private final RegiaoAgricolaService regiaoService;
    private final ZoneamentoAgricolaService zoneamentoService;

    @GetMapping("/pragas")
    public List<Praga> pragas(@RequestParam(required = false) String cultura) {
        if (cultura == null || cultura.isBlank()) {
            return pragaService.listar();
        }
        List<String> codigos = Arrays.stream(cultura.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .map(String::toUpperCase)
                .toList();
        return pragaService.listarPorCulturas(codigos);
    }

    @GetMapping("/regioes")
    public List<RegiaoAgricola> regioes() {
        return regiaoService.listar();
    }

    @GetMapping("/regioes/{uf}")
    public ResponseEntity<RegiaoAgricola> regiao(@PathVariable String uf) {
        return regiaoService.buscarPorUf(uf)
                .map(ResponseEntity::ok)
                .orElseThrow(() -> new ResourceNotFoundException("Região não encontrada para a UF: " + uf));
    }

    @GetMapping("/zoneamento")
    public List<ZoneamentoAgricola> zoneamento(@RequestParam String uf,
                                               @RequestParam(required = false) String cultura) {
        List<ZoneamentoAgricola> itens = zoneamentoService.listarPorUf(uf);
        if (cultura == null || cultura.isBlank()) {
            return itens;
        }
        String codigo = cultura.trim().toUpperCase();
        return itens.stream().filter(item -> codigo.equals(item.getCulturaCodigo())).toList();
    }
}

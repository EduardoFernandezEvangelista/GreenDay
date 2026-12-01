package br.com.senai.greenday.config;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import br.com.senai.greenday.model.RegiaoAgricola;
import br.com.senai.greenday.model.ZoneamentoAgricola;
import br.com.senai.greenday.service.CatalogoCulturaService;
import br.com.senai.greenday.service.RegiaoAgricolaService;
import br.com.senai.greenday.service.ZoneamentoAgricolaService;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@Order(4)
@RequiredArgsConstructor
public class ZoneamentoSeeder implements CommandLineRunner {

    private final ZoneamentoAgricolaService zoneamentoService;
    private final RegiaoAgricolaService regiaoService;
    private final CatalogoCulturaService catalogoCulturaService;
    private final ObjectMapper objectMapper;

    @Override
    public void run(String... args) throws Exception {
        List<EntradaJanela> janelas = objectMapper.readValue(
                new ClassPathResource("data/zoneamento-janelas.json").getInputStream(),
                new TypeReference<>() {});

        for (RegiaoAgricola regiao : regiaoService.listar()) {
            for (EntradaJanela janela : janelas) {
                if (janela.regiao() == null || !janela.regiao().trim().equalsIgnoreCase(regiao.getRegiao())) {
                    continue;
                }
                String codigo = janela.culturaCodigo().trim().toUpperCase();
                String nomeCultura = catalogoCulturaService.buscarPorCodigo(codigo)
                        .map(c -> c.getNome())
                        .orElse(codigo.equals("MILHO_SAFRINHA") ? "Milho safrinha (2? safra)" : codigo);

                ZoneamentoAgricola zoneamento = zoneamentoService
                        .buscar(regiao.getUf(), codigo)
                        .orElseGet(ZoneamentoAgricola::new);
                zoneamento.setUf(regiao.getUf());
                zoneamento.setRegiao(regiao.getRegiao());
                zoneamento.setCulturaCodigo(codigo);
                zoneamento.setCulturaNome(nomeCultura);
                zoneamento.setMesInicio(janela.mesInicio());
                zoneamento.setMesFim(janela.mesFim());
                zoneamento.setCicloMedioDias(janela.cicloMedioDias());
                zoneamento.setObservacoes(janela.observacoes());
                zoneamento.setFonte(janela.fonte());
                zoneamentoService.salvar(zoneamento);
            }
        }
    }

    private record EntradaJanela(
            String regiao,
            String culturaCodigo,
            Integer mesInicio,
            Integer mesFim,
            Integer cicloMedioDias,
            String observacoes,
            String fonte
    ) { }
}

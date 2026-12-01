package br.com.senai.greenday.config;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import br.com.senai.greenday.model.RegiaoAgricola;
import br.com.senai.greenday.service.RegiaoAgricolaService;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@Order(2)
@RequiredArgsConstructor
public class RegiaoAgricolaSeeder implements CommandLineRunner {

    private final RegiaoAgricolaService service;
    private final ObjectMapper objectMapper;

    @Override
    public void run(String... args) throws Exception {
        List<EntradaRegiao> entradas = objectMapper.readValue(
                new ClassPathResource("data/regioes-agricolas.json").getInputStream(),
                new TypeReference<>() {});

        for (EntradaRegiao entrada : entradas) {
            RegiaoAgricola regiao = service.buscarPorUf(entrada.uf()).orElseGet(RegiaoAgricola::new);
            regiao.setUf(entrada.uf().trim().toUpperCase());
            regiao.setRegiao(entrada.regiao());
            regiao.setClimaPredominante(entrada.climaPredominante());
            regiao.setTemperaturaMediaC(entrada.temperaturaMediaC());
            regiao.setPrecipitacaoAnualMm(entrada.precipitacaoAnualMm());
            regiao.setTiposSolo(entrada.tiposSolo());
            regiao.setAltitudeMediaM(entrada.altitudeMediaM());
            regiao.setCaracteristicas(entrada.caracteristicas());
            regiao.setCulturasDestacadas(entrada.culturasDestacadas());
            regiao.setFonte(entrada.fonte());
            service.salvar(regiao);
        }
    }

    private record EntradaRegiao(
            String uf,
            String regiao,
            String climaPredominante,
            Double temperaturaMediaC,
            Double precipitacaoAnualMm,
            String tiposSolo,
            Integer altitudeMediaM,
            String caracteristicas,
            String culturasDestacadas,
            String fonte
    ) { }
}

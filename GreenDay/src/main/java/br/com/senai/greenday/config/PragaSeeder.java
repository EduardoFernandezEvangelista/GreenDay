package br.com.senai.greenday.config;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import br.com.senai.greenday.model.Praga;
import br.com.senai.greenday.service.PragaService;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.util.LinkedHashSet;
import java.util.List;

@Component
@Order(3)
@RequiredArgsConstructor
public class PragaSeeder implements CommandLineRunner {

    private final PragaService service;
    private final ObjectMapper objectMapper;

    @Override
    public void run(String... args) throws Exception {
        List<EntradaPraga> entradas = objectMapper.readValue(
                new ClassPathResource("data/pragas-agricolas.json").getInputStream(),
                new TypeReference<>() {});

        for (EntradaPraga entrada : entradas) {
            Praga praga = service.buscarPorCodigo(entrada.codigo()).orElseGet(Praga::new);
            praga.setCodigo(entrada.codigo());
            praga.setNome(entrada.nome());
            praga.setNomeCientifico(entrada.nomeCientifico());
            praga.setCategoria(entrada.categoria());
            praga.setCulturasAfetadas(new LinkedHashSet<>(entrada.culturasAfetadas() == null
                    ? List.of() : entrada.culturasAfetadas()));
            praga.setDescricao(entrada.descricao());
            praga.setSintomas(entrada.sintomas());
            praga.setCondicoesFavoraveis(entrada.condicoesFavoraveis());
            praga.setEpocaOcorrencia(entrada.epocaOcorrencia());
            praga.setMonitoramento(entrada.monitoramento());
            praga.setControleCultural(entrada.controleCultural());
            praga.setControleBiologico(entrada.controleBiologico());
            praga.setControleQuimico(entrada.controleQuimico());
            praga.setManejoIntegrado(entrada.manejoIntegrado());
            praga.setFonte(entrada.fonte());
            service.salvar(praga);
        }
    }

    private record EntradaPraga(
            String codigo,
            String nome,
            String nomeCientifico,
            Praga.Categoria categoria,
            List<String> culturasAfetadas,
            String descricao,
            String sintomas,
            String condicoesFavoraveis,
            String epocaOcorrencia,
            String monitoramento,
            String controleCultural,
            String controleBiologico,
            String controleQuimico,
            String manejoIntegrado,
            String fonte
    ) { }
}

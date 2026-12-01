package br.com.senai.greenday.config;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import br.com.senai.greenday.model.CatalogoCultura;
import br.com.senai.greenday.service.CatalogoCulturaService;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.List;

/**
 * Carrega o catálogo regional a partir de um arquivo JSON versionável.
 *
 * Essa estratégia deixa os dados de domínio separados da lógica Java. Assim,
 * atualizar uma cultura ou adicionar uma UF não exige reescrever dezenas de
 * chamadas builder() dentro do código-fonte.
 */
@Component
@Order(1)
@RequiredArgsConstructor
public class CatalogoCulturaSeeder implements CommandLineRunner {

    private final CatalogoCulturaService service;
    private final ObjectMapper objectMapper;

    @Override
    public void run(String... args) throws Exception {
        List<EntradaCatalogo> entradas = carregarArquivo("data/catalogo-culturas.json", new TypeReference<>() {});
        for (EntradaCatalogo entrada : entradas) {
            service.criarSeNaoExistir(entrada.toEntity());
        }

        List<EntradaDetalhes> detalhes = carregarArquivo("data/culturas-detalhes.json", new TypeReference<>() {});
        for (EntradaDetalhes detalhe : detalhes) {
            service.aplicarDetalhes(detalhe.codigo(), detalhe.toEntity());
        }
    }

    private <T> List<T> carregarArquivo(String caminho, TypeReference<List<T>> tipo) throws IOException {
        ClassPathResource resource = new ClassPathResource(caminho);
        return objectMapper.readValue(resource.getInputStream(), tipo);
    }

    /**
     * DTO interno usado exclusivamente para desserializar o arquivo de referência.
     */
    private record EntradaCatalogo(
            String codigo,
            String nome,
            String categoria,
            String nomeCientifico,
            String descricao,
            String climaPreferencial,
            Double temperaturaMinC,
            Double temperaturaIdealMinC,
            Double temperaturaIdealMaxC,
            Double temperaturaMaxC,
            Double aguaCicloMinMm,
            Double aguaCicloMaxMm,
            String unidadeAguaReferencia,
            Double phMin,
            Double phMax,
            Double fatorDeplecaoMinP,
            Double fatorDeplecaoMaxP,
            String sensibilidadeAgua,
            String orientacaoUmidadeSolo,
            Integer cicloMedioDias,
            String cicloReferencia,
            String faseCritica,
            java.util.Set<String> estadosRecomendados,
            String fonte
    ) {
        CatalogoCultura toEntity() {
            return CatalogoCultura.builder()
                    .codigo(codigo)
                    .nome(nome)
                    .categoria(categoria)
                    .nomeCientifico(nomeCientifico)
                    .descricao(descricao)
                    .climaPreferencial(climaPreferencial)
                    .temperaturaMinC(temperaturaMinC)
                    .temperaturaIdealMinC(temperaturaIdealMinC)
                    .temperaturaIdealMaxC(temperaturaIdealMaxC)
                    .temperaturaMaxC(temperaturaMaxC)
                    .aguaCicloMinMm(aguaCicloMinMm)
                    .aguaCicloMaxMm(aguaCicloMaxMm)
                    .unidadeAguaReferencia(unidadeAguaReferencia)
                    .phMin(phMin)
                    .phMax(phMax)
                    .fatorDeplecaoMinP(fatorDeplecaoMinP)
                    .fatorDeplecaoMaxP(fatorDeplecaoMaxP)
                    .sensibilidadeAgua(sensibilidadeAgua)
                    .orientacaoUmidadeSolo(orientacaoUmidadeSolo)
                    .cicloMedioDias(cicloMedioDias)
                    .cicloReferencia(cicloReferencia)
                    .faseCritica(faseCritica)
                    .estadosRecomendados(estadosRecomendados)
                    .fonte(fonte)
                    .build();
        }
    }

    private record EntradaDetalhes(
            String codigo,
            String soloIdeal,
            String preparoSolo,
            String adubacao,
            String espacamento,
            String profundidadePlantio,
            String manejoIrrigacao,
            String colheita,
            String posColheita,
            String principaisPragas
    ) {
        CatalogoCultura toEntity() {
            return CatalogoCultura.builder()
                    .soloIdeal(soloIdeal)
                    .preparoSolo(preparoSolo)
                    .adubacao(adubacao)
                    .espacamento(espacamento)
                    .profundidadePlantio(profundidadePlantio)
                    .manejoIrrigacao(manejoIrrigacao)
                    .colheita(colheita)
                    .posColheita(posColheita)
                    .principaisPragas(principaisPragas)
                    .build();
        }
    }
}

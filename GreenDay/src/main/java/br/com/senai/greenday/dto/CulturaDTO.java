package br.com.senai.greenday.dto;

import br.com.senai.greenday.model.Cultura;
import lombok.*;

import java.time.LocalDate;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
/**
 * Transporta os dados de uma cultura pertencente a uma propriedade.
 */
public class CulturaDTO {
    private Long id;
    private String nome;
    private String categoria;
    private String descricao;
    private String variedade;
    private LocalDate dataPlantio;
    private LocalDate previsaoColheita;
    private Double areaOcupadaHectares;
    private Long propriedadeId;
    private Long catalogoCulturaId;
    private String nomeCientifico;
    private String climaPreferencial;
    private Double temperaturaMinC;
    private Double temperaturaIdealMinC;
    private Double temperaturaIdealMaxC;
    private Double temperaturaMaxC;
    private Double aguaCicloMinMm;
    private Double aguaCicloMaxMm;
    private String unidadeAguaReferencia;
    private Double phMin;
    private Double phMax;
    private Double fatorDeplecaoMinP;
    private Double fatorDeplecaoMaxP;
    private String sensibilidadeAgua;
    private String orientacaoUmidadeSolo;
    private Integer cicloMedioDias;
    private String fonte;
    private java.util.Set<String> estadosRecomendados;

    public static CulturaDTO fromEntity(Cultura cultura) {
        var catalogo = cultura.getCatalogoCultura();

        return CulturaDTO.builder()
                .id(cultura.getId())
                .nome(cultura.getNome())
                .categoria(catalogo != null ? catalogo.getCategoria() : null)
                .descricao(catalogo != null ? catalogo.getDescricao() : null)
                .variedade(cultura.getVariedade())
                .dataPlantio(cultura.getDataPlantio())
                .previsaoColheita(cultura.getPrevisaoColheita())
                .areaOcupadaHectares(cultura.getAreaOcupadaHectares())
                .propriedadeId(cultura.getPropriedade() != null ? cultura.getPropriedade().getId() : null)
                .catalogoCulturaId(catalogo != null ? catalogo.getId() : null)
                .nomeCientifico(catalogo != null ? catalogo.getNomeCientifico() : null)
                .climaPreferencial(catalogo != null ? catalogo.getClimaPreferencial() : null)
                .temperaturaMinC(catalogo != null ? catalogo.getTemperaturaMinC() : null)
                .temperaturaIdealMinC(catalogo != null ? catalogo.getTemperaturaIdealMinC() : null)
                .temperaturaIdealMaxC(catalogo != null ? catalogo.getTemperaturaIdealMaxC() : null)
                .temperaturaMaxC(catalogo != null ? catalogo.getTemperaturaMaxC() : null)
                .aguaCicloMinMm(catalogo != null ? catalogo.getAguaCicloMinMm() : null)
                .aguaCicloMaxMm(catalogo != null ? catalogo.getAguaCicloMaxMm() : null)
                .unidadeAguaReferencia(catalogo != null ? catalogo.getUnidadeAguaReferencia() : null)
                .phMin(catalogo != null ? catalogo.getPhMin() : null)
                .phMax(catalogo != null ? catalogo.getPhMax() : null)
                .fatorDeplecaoMinP(catalogo != null ? catalogo.getFatorDeplecaoMinP() : null)
                .fatorDeplecaoMaxP(catalogo != null ? catalogo.getFatorDeplecaoMaxP() : null)
                .sensibilidadeAgua(catalogo != null ? catalogo.getSensibilidadeAgua() : null)
                .orientacaoUmidadeSolo(catalogo != null ? catalogo.getOrientacaoUmidadeSolo() : null)
                .cicloMedioDias(catalogo != null ? catalogo.getCicloMedioDias() : null)
                .fonte(catalogo != null ? catalogo.getFonte() : null)
                .estadosRecomendados(catalogo != null ? catalogo.getEstadosRecomendados() : null)
                .build();
    }
}

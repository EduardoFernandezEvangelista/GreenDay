package br.com.senai.greenday.dto;

import br.com.senai.greenday.model.CatalogoCultura;
import lombok.*;

import java.util.Set;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
/**
 * Transporta as especificações técnicas do catálogo de culturas para telas e recomendações.
 */
public class CatalogoCulturaDTO {
    private Long id;
    private String codigo;
    private String nome;
    private String categoria;
    private String nomeCientifico;
    private String descricao;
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
    private String cicloReferencia;
    private String faseCritica;
    private Set<String> estadosRecomendados;
    private String soloIdeal;
    private String preparoSolo;
    private String adubacao;
    private String espacamento;
    private String profundidadePlantio;
    private String manejoIrrigacao;
    private String colheita;
    private String posColheita;
    private String principaisPragas;
    private String fonte;

    public static CatalogoCulturaDTO fromEntity(CatalogoCultura c) {
        return CatalogoCulturaDTO.builder()
                .id(c.getId())
                .codigo(c.getCodigo())
                .nome(c.getNome())
                .categoria(c.getCategoria())
                .nomeCientifico(c.getNomeCientifico())
                .descricao(c.getDescricao())
                .climaPreferencial(c.getClimaPreferencial())
                .temperaturaMinC(c.getTemperaturaMinC())
                .temperaturaIdealMinC(c.getTemperaturaIdealMinC())
                .temperaturaIdealMaxC(c.getTemperaturaIdealMaxC())
                .temperaturaMaxC(c.getTemperaturaMaxC())
                .aguaCicloMinMm(c.getAguaCicloMinMm())
                .aguaCicloMaxMm(c.getAguaCicloMaxMm())
                .unidadeAguaReferencia(c.getUnidadeAguaReferencia())
                .phMin(c.getPhMin())
                .phMax(c.getPhMax())
                .fatorDeplecaoMinP(c.getFatorDeplecaoMinP())
                .fatorDeplecaoMaxP(c.getFatorDeplecaoMaxP())
                .sensibilidadeAgua(c.getSensibilidadeAgua())
                .orientacaoUmidadeSolo(c.getOrientacaoUmidadeSolo())
                .cicloMedioDias(c.getCicloMedioDias())
                .cicloReferencia(c.getCicloReferencia())
                .faseCritica(c.getFaseCritica())
                .estadosRecomendados(c.getEstadosRecomendados())
                .soloIdeal(c.getSoloIdeal())
                .preparoSolo(c.getPreparoSolo())
                .adubacao(c.getAdubacao())
                .espacamento(c.getEspacamento())
                .profundidadePlantio(c.getProfundidadePlantio())
                .manejoIrrigacao(c.getManejoIrrigacao())
                .colheita(c.getColheita())
                .posColheita(c.getPosColheita())
                .principaisPragas(c.getPrincipaisPragas())
                .fonte(c.getFonte())
                .build();
    }
}

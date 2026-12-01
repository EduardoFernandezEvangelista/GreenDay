package br.com.senai.greenday.model;

import jakarta.persistence.*;
import lombok.*;

import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Catálogo técnico do GreenDay.
 *
 * Esta entidade representa conhecimento de refer�ncia do sistema e N?fO uma
 * planta��o concreta da fazenda. Uma {@link Cultura} aponta para este cat�logo.
 *
 * O cat�logo tamb�m registra os estados brasileiros em que uma cultura foi
 * indicada como op��o pelo material de base do projeto. Essa associa��o � usada
 * para filtrar e recomendar culturas conforme a UF da propriedade.
 *
 * Os par�metros agron�micos são referências iniciais. Eles n�o substituem uma
 * recomenda��o t�cnica local, porque cultivar, solo, fase de desenvolvimento,
 * altitude e manejo podem alterar as exig�ncias reais.
 */
@Entity
@Table(name = "catalogo_culturas", uniqueConstraints = {
        @UniqueConstraint(name = "uk_catalogo_cultura_codigo", columnNames = "codigo")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CatalogoCultura {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 60)
    private String codigo;

    @Column(nullable = false, length = 120)
    private String nome;

    @Column(length = 80)
    private String categoria;

    @Column(length = 160)
    private String nomeCientifico;

    @Column(length = 1000)
    private String descricao;

    @Column(length = 800)
    private String climaPreferencial;

    private Double temperaturaMinC;
    private Double temperaturaIdealMinC;
    private Double temperaturaIdealMaxC;
    private Double temperaturaMaxC;

    /** Faixa de �gua da refer�ncia; a unidade � informada por unidadeAguaReferencia. */
    private Double aguaCicloMinMm;
    private Double aguaCicloMaxMm;

    @Column(length = 20)
    private String unidadeAguaReferencia;

    private Double phMin;
    private Double phMax;

    /**
     * Fator p de deple��o permitida, quando a refer�ncia disponível fornece
     * esse par�metro. A unidade do sensor N?fO deve ser confundida com esse fator.
     */
    private Double fatorDeplecaoMinP;
    private Double fatorDeplecaoMaxP;

    @Column(length = 20)
    private String sensibilidadeAgua;

    @Column(length = 1000)
    private String orientacaoUmidadeSolo;

    private Integer cicloMedioDias;

    @Column(length = 60)
    private String cicloReferencia;

    @Column(length = 1000)
    private String faseCritica;

    /** UFs nas quais esta cultura � oferecida como op��o/recomenda��o regional. */
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "catalogo_cultura_estados", joinColumns = @JoinColumn(name = "catalogo_cultura_id"))
    @Column(name = "uf", nullable = false, length = 2)
    @Builder.Default
    private Set<String> estadosRecomendados = new LinkedHashSet<>();

    @Column(columnDefinition = "TEXT")
    private String soloIdeal;

    @Column(columnDefinition = "TEXT")
    private String preparoSolo;

    @Column(columnDefinition = "TEXT")
    private String adubacao;

    @Column(columnDefinition = "TEXT")
    private String espacamento;

    @Column(columnDefinition = "TEXT")
    private String profundidadePlantio;

    @Column(columnDefinition = "TEXT")
    private String manejoIrrigacao;

    @Column(columnDefinition = "TEXT")
    private String colheita;

    @Column(columnDefinition = "TEXT")
    private String posColheita;

    @Column(columnDefinition = "TEXT")
    private String principaisPragas;

    @Column(length = 500)
    private String fonte;
}

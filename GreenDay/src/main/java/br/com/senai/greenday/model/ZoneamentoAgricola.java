package br.com.senai.greenday.model;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "zoneamento_agricola", uniqueConstraints = {
        @UniqueConstraint(name = "uk_zoneamento_uf_cultura", columnNames = {"uf", "codigo_cultura"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ZoneamentoAgricola {

    private static final String[] MESES = {
            "", "janeiro", "fevereiro", "março", "abril", "maio", "junho",
            "julho", "agosto", "setembro", "outubro", "novembro", "dezembro"
    };

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 2)
    private String uf;

    @Column(length = 60)
    private String regiao;

    @Column(name = "codigo_cultura", nullable = false, length = 60)
    private String culturaCodigo;

    @Column(length = 120)
    private String culturaNome;

    private Integer mesInicio;
    private Integer mesFim;
    private Integer cicloMedioDias;

    @Column(columnDefinition = "TEXT")
    private String observacoes;

    @Column(length = 500)
    private String fonte;

    public String getJanelaPlantio() {
        if (mesInicio == null || mesFim == null) {
            return "não informada";
        }
        if (mesInicio.equals(mesFim)) {
            return MESES[mesInicio];
        }
        return MESES[mesInicio] + " a " + MESES[mesFim];
    }
}

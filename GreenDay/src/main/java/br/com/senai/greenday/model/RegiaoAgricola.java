package br.com.senai.greenday.model;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "regioes_agricolas", uniqueConstraints = {
        @UniqueConstraint(name = "uk_regiao_uf", columnNames = "uf")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RegiaoAgricola {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 2)
    private String uf;

    @Column(length = 60)
    private String regiao;

    @Column(length = 500)
    private String climaPredominante;

    private Double temperaturaMediaC;
    private Double precipitacaoAnualMm;

    @Column(length = 800)
    private String tiposSolo;

    private Integer altitudeMediaM;

    @Column(columnDefinition = "TEXT")
    private String caracteristicas;

    @Column(length = 800)
    private String culturasDestacadas;

    @Column(length = 500)
    private String fonte;
}

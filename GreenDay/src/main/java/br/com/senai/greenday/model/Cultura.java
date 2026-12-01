package br.com.senai.greenday.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;

@Entity
@Table(name = "culturas")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Cultura {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String nome;

    /**
     * Referência técnica do cultivo selecionado pelo produtor.
     *
     * O campo "nome" continua armazenado por compatibilidade com a versão em
     * desenvolvimento, mas novas culturas passam a receber esse nome a partir
     * do catálogo no servidor.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "catalogo_cultura_id")
    @JsonIgnore
    private CatalogoCultura catalogoCultura;

    private String variedade;
    private LocalDate dataPlantio;
    private LocalDate previsaoColheita;
    private Double areaOcupadaHectares;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "propriedade_id", nullable = false)
    @JsonIgnore
    private Propriedade propriedade;
}

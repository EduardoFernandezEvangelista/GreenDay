package br.com.senai.greenday.model;

import jakarta.persistence.*;
import lombok.*;

import java.util.LinkedHashSet;
import java.util.Set;

@Entity
@Table(name = "pragas_agricolas", uniqueConstraints = {
        @UniqueConstraint(name = "uk_praga_codigo", columnNames = "codigo")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Praga {

    public enum Categoria {
        PRAGA, DOENCA, NEMATODE, ERVA_DANINHA
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 80)
    private String codigo;

    @Column(nullable = false, length = 180)
    private String nome;

    @Column(length = 180)
    private String nomeCientifico;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private Categoria categoria;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "praga_culturas", joinColumns = @JoinColumn(name = "praga_id"))
    @Column(name = "codigo_cultura", length = 60)
    @Builder.Default
    private Set<String> culturasAfetadas = new LinkedHashSet<>();

    @Column(columnDefinition = "TEXT")
    private String descricao;

    @Column(columnDefinition = "TEXT")
    private String sintomas;

    @Column(columnDefinition = "TEXT")
    private String condicoesFavoraveis;

    @Column(columnDefinition = "TEXT")
    private String epocaOcorrencia;

    @Column(columnDefinition = "TEXT")
    private String monitoramento;

    @Column(columnDefinition = "TEXT")
    private String controleCultural;

    @Column(columnDefinition = "TEXT")
    private String controleBiologico;

    @Column(columnDefinition = "TEXT")
    private String controleQuimico;

    @Column(columnDefinition = "TEXT")
    private String manejoIntegrado;

    @Column(length = 500)
    private String fonte;
}

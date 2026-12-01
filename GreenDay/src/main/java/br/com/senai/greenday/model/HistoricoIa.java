package br.com.senai.greenday.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "ia_historico")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class HistoricoIa {

    public enum Avaliacao {
        SEM_AVALIACAO, POSITIVA, NEGATIVA
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario;

    private Long propriedadeId;

    @Column(columnDefinition = "TEXT", nullable = false)
    private String pergunta;

    @Column(columnDefinition = "TEXT", nullable = false)
    private String resposta;

    @Column(length = 80)
    private String modelo;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    @Builder.Default
    private Avaliacao avaliacao = Avaliacao.SEM_AVALIACAO;

    @Column(columnDefinition = "TEXT")
    private String correcao;

    private LocalDateTime criadoEm;

    @PrePersist
    void aoCriar() {
        if (criadoEm == null) criadoEm = LocalDateTime.now();
    }
}

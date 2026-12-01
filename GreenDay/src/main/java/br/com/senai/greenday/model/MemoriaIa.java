package br.com.senai.greenday.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "ia_memorias")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MemoriaIa {

    public enum Tipo {
        FATO, PREFERENCIA, CORRECAO, RESPOSTA_APROVADA
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario;

    private Long propriedadeId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private Tipo tipo;

    @Column(length = 160)
    private String titulo;

    @Column(columnDefinition = "TEXT", nullable = false)
    private String conteudo;

    @Column(columnDefinition = "TEXT")
    private String perguntaOriginal;

    @Builder.Default
    private int reforcos = 1;

    @Builder.Default
    private boolean ativo = true;

    private LocalDateTime criadoEm;
    private LocalDateTime atualizadoEm;

    @PrePersist
    void aoCriar() {
        if (criadoEm == null) criadoEm = LocalDateTime.now();
        if (atualizadoEm == null) atualizadoEm = criadoEm;
    }

    @PreUpdate
    void aoAtualizar() {
        atualizadoEm = LocalDateTime.now();
    }
}

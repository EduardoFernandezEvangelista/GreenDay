package br.com.senai.greenday.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "irrigacoes")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Irrigacao {

    public enum Status { AGENDADA, EM_ANDAMENTO, CONCLUIDA, CANCELADA, FALHA }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "propriedade_id", nullable = false)
    @JsonIgnore
    private Propriedade propriedade;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cultura_id")
    @JsonIgnore
    private Cultura cultura;

    /** Momento desejado para iniciar a irrigação. */
    private LocalDateTime programadaPara;

    /** Momento real em que a irrigação foi iniciada. */
    private LocalDateTime inicio;

    /** Momento real em que a irrigação foi concluída. */
    private LocalDateTime fim;

    /** Lâmina planejada em milímetros. Um mm sobre 1 ha equivale a 10.000 L. */
    private Double laminaMilimetros;

    /** Volume calculado a partir da área da cultura e da lâmina planejada. */
    private Double volumeEstimadoLitros;

    /** Volume real informado ao concluir a operação. */
    private Double volumeLitros;

    @Column(length = 500)
    private String observacao;

    @Enumerated(EnumType.STRING)
    @Builder.Default
    private Status status = Status.AGENDADA;

    @Builder.Default
    private boolean automatica = false;
}

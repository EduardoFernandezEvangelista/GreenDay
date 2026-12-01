package br.com.senai.greenday.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "dados_sensor", indexes = {
        @Index(name = "idx_dados_sensor_sensor_data", columnList = "sensor_id, medido_em")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
/**
 * Representa uma leitura histórica recebida de um sensor.
 */
public class DadosSensor {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sensor_id", nullable = false)
    @JsonIgnore
    private Sensor sensor;

    @Column(nullable = false)
    private Double valor;

    @Builder.Default
    private LocalDateTime medidoEm = LocalDateTime.now();
}

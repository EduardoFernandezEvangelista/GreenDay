package br.com.senai.greenday.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Index;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/** Snapshot do estado do dispositivo; séries numéricas permanecem em Sensor/DadosSensor. */
@Entity
@Table(name = "esp32_leituras", indexes = {
        @Index(name = "idx_esp32_leitura_dispositivo_data", columnList = "esp32_id, coletado_em")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Esp32Leitura {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "esp32_id", nullable = false)
    private Esp32 esp32;

    @Column(nullable = false)
    private boolean online;

    private Boolean bombaLigada;

    @Column(length = 20)
    private String modoOperacao;

    @Column(length = 500)
    private String erro;

    @Column(nullable = false)
    private LocalDateTime coletadoEm;
}

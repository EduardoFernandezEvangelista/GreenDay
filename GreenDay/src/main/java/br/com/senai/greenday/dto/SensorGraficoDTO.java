package br.com.senai.greenday.dto;

import lombok.*;

import java.time.LocalDateTime;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
/**
 * Estrutura os pontos históricos de um sensor no formato consumido pelos gráficos.
 */
public class SensorGraficoDTO {
    private Long sensorId;
    private String sensorNome;
    private String tipo;
    private String unidadeMedida;
    private String fonte;
    private List<Ponto> pontos;

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Ponto {
        private long timestamp;
        private Double valor;
        private LocalDateTime dataHora;
    }
}

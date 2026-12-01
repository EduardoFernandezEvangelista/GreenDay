package br.com.senai.greenday.dto;

import br.com.senai.greenday.model.Clima;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
/**
 * Transporta as condições meteorológicas e a data da última coleta para o frontend.
 */
public class ClimaDTO {
    private Long id;
    private Double temperaturaCelsius;
    private Double temperaturaAparenteCelsius;
    private Double umidadeRelativa;
    private Double precipitacaoMm;
    private Double velocidadeVentoKmh;
    private Double direcaoVentoGraus;
    private Double coberturaNuvensPercentual;
    private String descricao;
    private LocalDateTime coletadoEm;

    public static ClimaDTO fromEntity(Clima c) {
        return ClimaDTO.builder()
                .id(c.getId())
                .temperaturaCelsius(c.getTemperaturaCelsius())
                .temperaturaAparenteCelsius(c.getTemperaturaAparenteCelsius())
                .umidadeRelativa(c.getUmidadeRelativa())
                .precipitacaoMm(c.getPrecipitacaoMm())
                .velocidadeVentoKmh(c.getVelocidadeVentoKmh())
                .direcaoVentoGraus(c.getDirecaoVentoGraus())
                .coberturaNuvensPercentual(c.getCoberturaNuvensPercentual())
                .descricao(c.getDescricao())
                .coletadoEm(c.getColetadoEm())
                .build();
    }
}

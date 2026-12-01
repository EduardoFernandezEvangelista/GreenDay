package br.com.senai.greenday.dto;

import lombok.*;

/** Sugestão de lâmina de irrigação calculada a partir dos dados da fazenda e da cultura. */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SugestaoIrrigacaoDTO {
    private Double laminaMilimetros;
    private Double volumeEstimadoLitros;
    private String justificativa;
    private String fonte;
}

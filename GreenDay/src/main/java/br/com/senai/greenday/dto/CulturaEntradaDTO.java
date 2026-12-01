package br.com.senai.greenday.dto;

import java.time.LocalDate;

import lombok.*;


@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
/**
 * Representa somente os dados que o produtor pode informar ao cadastrar ou editar uma cultura.
 */
public class CulturaEntradaDTO {
    private Long catalogoCulturaId;
    private String variedade;
    private LocalDate dataPlantio;
    private Double areaOcupadaHectares;
}

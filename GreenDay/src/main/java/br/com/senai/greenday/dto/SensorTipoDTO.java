package br.com.senai.greenday.dto;

import br.com.senai.greenday.model.Sensor;

/**
 * Representa um tipo de sensor e a unidade de medida que o sistema determina automaticamente para ele.
 */
public record SensorTipoDTO(
        String codigo,
        String descricao,
        String unidadeMedida
) {
    public static SensorTipoDTO fromTipo(Sensor.Tipo tipo) {
        return new SensorTipoDTO(tipo.name(), tipo.getDescricao(), tipo.getUnidadeMedida());
    }
}

package br.com.senai.greenday.dto;

import lombok.*;

/** Dados que o usuário web informa ao cadastrar um dispositivo ESP32. */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class Esp32EntradaDTO {
    private String apelido;
    private String codigoDispositivo;
    private String enderecoIp;
    private String firmwareVersao;
}

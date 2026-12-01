package br.com.senai.greenday.dto;

import br.com.senai.greenday.model.Esp32;
import lombok.*;

import java.time.LocalDateTime;

/** Representa um ESP32 sem expor diretamente a entidade JPA. */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Esp32DTO {
    private Long id;
    private String codigoDispositivo;
    private String apelido;
    private String enderecoIp;
    private String firmwareVersao;
    private boolean online;
    private LocalDateTime ultimoContato;
    private String modoOperacao;
    private Boolean bombaLigada;
    private String ultimoErroIoT;
    private Long propriedadeId;

    public static Esp32DTO fromEntity(Esp32 e) {
        return Esp32DTO.builder()
                .id(e.getId())
                .codigoDispositivo(e.getCodigoDispositivo())
                .apelido(e.getApelido())
                .enderecoIp(e.getEnderecoIp())
                .firmwareVersao(e.getFirmwareVersao())
                .online(e.isOnline())
                .ultimoContato(e.getUltimoContato())
                .modoOperacao(e.getModoOperacao())
                .bombaLigada(e.getBombaLigada())
                .ultimoErroIoT(e.getUltimoErroIoT())
                .propriedadeId(e.getPropriedade() != null ? e.getPropriedade().getId() : null)
                .build();
    }
}

package br.com.senai.greenday.dto;

import br.com.senai.greenday.model.Esp32Leitura;
import lombok.*;
import java.time.LocalDateTime;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Esp32LeituraDTO {
    private Long id;
    private Long esp32Id;
    private String dispositivo;
    private String enderecoIp;
    private boolean online;
    private Boolean bombaLigada;
    private String modoOperacao;
    private String erro;
    private LocalDateTime coletadoEm;

    public static Esp32LeituraDTO fromEntity(Esp32Leitura leitura) {
        return Esp32LeituraDTO.builder()
                .id(leitura.getId())
                .esp32Id(leitura.getEsp32().getId())
                .dispositivo(leitura.getEsp32().getApelido())
                .enderecoIp(leitura.getEsp32().getEnderecoIp())
                .online(leitura.isOnline())
                .bombaLigada(leitura.getBombaLigada())
                .modoOperacao(leitura.getModoOperacao())
                .erro(leitura.getErro())
                .coletadoEm(leitura.getColetadoEm())
                .build();
    }
}

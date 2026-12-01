package br.com.senai.greenday.dto;

import lombok.*;
import java.time.LocalDateTime;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class ConsultaEsp32DTO {
    private String ip;
    private String recurso;
    private boolean online;
    private LocalDateTime consultadoEm;
    private Object dados;
    private String erro;
    private String mensagem;
}

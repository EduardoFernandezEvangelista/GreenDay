package br.com.senai.greenday.dto;

import lombok.*;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RespostaIaDTO {
    private String resposta;
    private String modelo;
    private Long historicoId;

    @Builder.Default
    private List<String> alertasGerados = new ArrayList<>();
}
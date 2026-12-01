package br.com.senai.greenday.dto;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class IaSugestaoDTO {
    private String categoria;
    private String titulo;
    private String descricao;
}

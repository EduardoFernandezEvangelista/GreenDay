package br.com.senai.greenday.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ConsultaIaDTO {

    @NotBlank(message = "Escreva uma pergunta para o assistente.")
    @Size(max = 2000, message = "A pergunta deve ter no máximo 2000 caracteres.")
    private String pergunta;

    @Valid
    @Size(max = 24, message = "O histórico enviado é grande demais.")
    private List<Mensagem> historico;

    private Long propriedadeId;

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class Mensagem {

        @NotBlank(message = "O papel da mensagem é obrigatório.")
        @Pattern(regexp = "user|model", message = "Papel inválido no histórico.")
        private String papel;

        @NotBlank(message = "O conteúdo da mensagem é obrigatório.")
        @Size(max = 4000, message = "Cada mensagem do histórico deve ter no máximo 4000 caracteres.")
        private String conteudo;
    }
}
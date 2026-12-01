package br.com.senai.greenday.dto;

import lombok.*;

import java.time.LocalDateTime;

/**
 * Dados que o frontend pode enviar para criar um agendamento de irrigação.
 * O servidor resolve a cultura pelo ID e calcula o volume estimado; o cliente
 * não pode fabricar uma relação cultura/propriedade inconsistente.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class IrrigacaoEntradaDTO {
    private Long culturaId;
    private LocalDateTime programadaPara;
    private Double laminaMilimetros;
    private String observacao;
    private boolean automatica;
}

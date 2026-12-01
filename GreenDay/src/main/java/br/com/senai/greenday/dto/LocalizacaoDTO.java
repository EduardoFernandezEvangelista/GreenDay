package br.com.senai.greenday.dto;

import lombok.*;

/**
 * Resultado consolidado da consulta de localização.
 *
 * O GreenDay recebe um CEP, consulta os dados postais no ViaCEP e tenta obter
 * também coordenadas aproximadas da localidade. Os campos adicionais (região,
 * DDD e complemento) ajudam a apresentar ao produtor exatamente o que foi
 * identificado antes de salvar a propriedade.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LocalizacaoDTO {
    private String cep;
    private String logradouro;
    private String complemento;
    private String bairro;
    private String cidade;
    private String uf;
    private String estado;
    private String regiao;
    private String ibge;
    private String ddd;
    private Double latitude;
    private Double longitude;
    private Double altitude;
}

package br.com.senai.greenday.dto;

import br.com.senai.greenday.model.Irrigacao;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
/**
 * Transporta informações de uma programação ou execução de irrigação.
 */
public class IrrigacaoDTO {
    private Long id;
    private Long culturaId;
    private String culturaNome;
    private Double areaCulturaHectares;
    private LocalDateTime programadaPara;
    private LocalDateTime inicio;
    private LocalDateTime fim;
    private Double laminaMilimetros;
    private Double volumeEstimadoLitros;
    private Double volumeLitros;
    private Irrigacao.Status status;
    private boolean automatica;
    private String observacao;

    private Double aguaCicloMinMm;
    private Double aguaCicloMaxMm;
    private String unidadeAguaReferencia;
    private Double fatorDeplecaoMinP;
    private Double fatorDeplecaoMaxP;
    private String orientacaoUmidadeSolo;

    public static IrrigacaoDTO fromEntity(Irrigacao i) {
        var cultura = i.getCultura();
        var catalogo = cultura != null ? cultura.getCatalogoCultura() : null;

        return IrrigacaoDTO.builder()
                .id(i.getId())
                .culturaId(cultura != null ? cultura.getId() : null)
                .culturaNome(cultura != null ? cultura.getNome() : null)
                .areaCulturaHectares(cultura != null ? cultura.getAreaOcupadaHectares() : null)
                .programadaPara(i.getProgramadaPara())
                .inicio(i.getInicio())
                .fim(i.getFim())
                .laminaMilimetros(i.getLaminaMilimetros())
                .volumeEstimadoLitros(i.getVolumeEstimadoLitros())
                .volumeLitros(i.getVolumeLitros())
                .status(i.getStatus())
                .automatica(i.isAutomatica())
                .observacao(i.getObservacao())
                .aguaCicloMinMm(catalogo != null ? catalogo.getAguaCicloMinMm() : null)
                .aguaCicloMaxMm(catalogo != null ? catalogo.getAguaCicloMaxMm() : null)
                .unidadeAguaReferencia(catalogo != null ? catalogo.getUnidadeAguaReferencia() : null)
                .fatorDeplecaoMinP(catalogo != null ? catalogo.getFatorDeplecaoMinP() : null)
                .fatorDeplecaoMaxP(catalogo != null ? catalogo.getFatorDeplecaoMaxP() : null)
                .orientacaoUmidadeSolo(catalogo != null ? catalogo.getOrientacaoUmidadeSolo() : null)
                .build();
    }
}

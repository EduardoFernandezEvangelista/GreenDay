package br.com.senai.greenday.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.*;
import lombok.*;

import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "sensores")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Sensor {

    /**
     * Tipos de sensores aceitos pelo GreenDay.
     *
     * A unidade de medida N?fO deve ser digitada pelo usu�rio. Cada tipo j�
     * conhece a unidade padr�o do dado que representa. Isso elimina uma
     * entrada redundante e impede inconsist�ncias como um sensor de temperatura
     * cadastrado manualmente com "%".
     */
    @Getter
    public enum Tipo {
        UMIDADE_SOLO("Umidade do solo", "%"),
        UMIDADE_AR("Umidade do ar", "%"),
        TEMPERATURA("Temperatura", "�C"),
        LUMINOSIDADE("Luminosidade", "lux"),
        PH_SOLO("pH do solo", "pH"),
        CHUVA("Chuva", "mm");

        private final String descricao;
        private final String unidadeMedida;

        Tipo(String descricao, String unidadeMedida) {
            this.descricao = descricao;
            this.unidadeMedida = unidadeMedida;
        }
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String nome;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Tipo tipo;

    /**
     * Mantemos a coluna para n�o quebrar bancos j� criados durante o
     * desenvolvimento. Entretanto, ela � somente leitura na API e o valor �
     * recalculado pelo servidor a partir de {@link Tipo} antes de salvar.
     *
     * Assim, a unidade deixa de ser uma decisão do frontend e passa a ser uma
     * regra do domínio.
     */
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private String unidadeMedida;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "propriedade_id", nullable = false)
    @JsonIgnore
    private Propriedade propriedade;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "esp32_id")
    @JsonIgnore
    private Esp32 esp32;

    /** Hist�rico de leituras pertencente ao sensor. */
    @OneToMany(mappedBy = "sensor", cascade = CascadeType.ALL, orphanRemoval = true)
    @JsonIgnore
    @Builder.Default
    private List<DadosSensor> leituras = new ArrayList<>();

    /**
     * Exp�e a unidade j� derivada do tipo. O banco continua armazenando a
     * coluna antiga por compatibilidade, mas o valor apresentado ao frontend
     * vem sempre da defini��o do enum.
     */
    @JsonProperty("unidadeMedida")
    public String getUnidadeMedidaDerivada() {
        return tipo != null ? tipo.getUnidadeMedida() : unidadeMedida;
    }
}

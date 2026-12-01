package br.com.senai.greenday.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.*;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "propriedades")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Propriedade {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String nome;

    private String cep;
    private String endereco;
    private String complemento;
    private String bairro;
    private String cidade;
    private String estado;
    /** Região geográfica brasileira informada pelo serviço postal. */
    private String regiao;
    /** UF de dois caracteres usada pelo catálogo regional (ex.: SP). */
    @Column(length = 2)
    private String uf;
    /** Código IBGE da localidade devolvido pelo ViaCEP, quando disponível. */
    @Column(length = 10)
    private String codigoIbge;
    /** DDD principal associado à localidade retornada pelo CEP. */
    @Column(length = 4)
    private String ddd;
    private String descricao;
    private Double areaHectares;
    private Double latitude;
    private Double longitude;
    private Double altitude;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "usuario_id", nullable = false)
    @JsonIgnore
    private Usuario proprietario;

    @Builder.Default
    @OneToMany(mappedBy = "propriedade", cascade = CascadeType.ALL, orphanRemoval = true)
    @JsonIgnore
    private List<Cultura> culturas = new ArrayList<>();

    @Builder.Default
    @OneToMany(mappedBy = "propriedade", cascade = CascadeType.ALL, orphanRemoval = true)
    @JsonIgnore
    private List<Sensor> sensores = new ArrayList<>();

    /** Histórico meteorológico pertencente exclusivamente à propriedade. */
    @Builder.Default
    @OneToMany(mappedBy = "propriedade", cascade = CascadeType.ALL, orphanRemoval = true)
    @JsonIgnore
    private List<Clima> climas = new ArrayList<>();

    /** Alertas gerados dentro do contexto da propriedade. */
    @Builder.Default
    @OneToMany(mappedBy = "propriedade", cascade = CascadeType.ALL, orphanRemoval = true)
    @JsonIgnore
    private List<Alerta> alertas = new ArrayList<>();

    /** Agenda e histórico de irrigação da propriedade. */
    @Builder.Default
    @OneToMany(mappedBy = "propriedade", cascade = CascadeType.ALL, orphanRemoval = true)
    @JsonIgnore
    private List<Irrigacao> irrigacoes = new ArrayList<>();

    /** Dispositivos ESP32 vinculados à propriedade. */
    @Builder.Default
    @OneToMany(mappedBy = "propriedade", cascade = CascadeType.ALL, orphanRemoval = true)
    @JsonIgnore
    private List<Esp32> esp32s = new ArrayList<>();

    /** Recomendações persistidas no contexto da propriedade. */
    @Builder.Default
    @OneToMany(mappedBy = "propriedade", cascade = CascadeType.ALL, orphanRemoval = true)
    @JsonIgnore
    private List<Recomendacao> recomendacoes = new ArrayList<>();
}

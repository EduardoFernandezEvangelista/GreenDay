package br.com.senai.greenday.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "esp32_dispositivos")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Esp32 {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 80)
    private String codigoDispositivo;

    private String apelido;
    private String enderecoIp;
    private String firmwareVersao;

    @Builder.Default
    private boolean online = false;

    private LocalDateTime ultimoContato;

    /** ?sltimo estado confirmado pelo firmware de irriga��o. */
    @Column(length = 20)
    private String modoOperacao;

    private Boolean bombaLigada;

    /** In�cio da contagem de tempo da bomba, usado pelo limite de seguran�a. */
    private LocalDateTime bombaLigadaEm;

    @Column(length = 500)
    private String ultimoErroIoT;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "propriedade_id")
    @JsonIgnore
    private Propriedade propriedade;

    /** Snapshots são removidos junto com o dispositivo, sem deixar histórico �rf�o. */
    @OneToMany(mappedBy = "esp32", cascade = CascadeType.ALL, orphanRemoval = true)
    @JsonIgnore
    @Builder.Default
    private List<Esp32Leitura> leiturasIoT = new ArrayList<>();
}

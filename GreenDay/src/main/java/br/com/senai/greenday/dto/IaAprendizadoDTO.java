package br.com.senai.greenday.dto;

import br.com.senai.greenday.model.HistoricoIa;
import br.com.senai.greenday.model.MemoriaIa;
import lombok.*;

import java.time.LocalDateTime;

public class IaAprendizadoDTO {

    @Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
    public static class Memoria {
        private Long id;
        private String tipo;
        private String titulo;
        private String conteudo;
        private String perguntaOriginal;
        private Long propriedadeId;
        private int reforcos;
        private LocalDateTime criadoEm;

        public static Memoria fromEntity(MemoriaIa m) {
            return Memoria.builder()
                    .id(m.getId())
                    .tipo(m.getTipo() == null ? null : m.getTipo().name())
                    .titulo(m.getTitulo())
                    .conteudo(m.getConteudo())
                    .perguntaOriginal(m.getPerguntaOriginal())
                    .propriedadeId(m.getPropriedadeId())
                    .reforcos(m.getReforcos())
                    .criadoEm(m.getCriadoEm())
                    .build();
        }
    }

    @Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
    public static class Historico {
        private Long id;
        private String pergunta;
        private String resposta;
        private String modelo;
        private String avaliacao;
        private String correcao;
        private Long propriedadeId;
        private LocalDateTime criadoEm;

        public static Historico fromEntity(HistoricoIa h) {
            return Historico.builder()
                    .id(h.getId())
                    .pergunta(h.getPergunta())
                    .resposta(h.getResposta())
                    .modelo(h.getModelo())
                    .avaliacao(h.getAvaliacao() == null ? null : h.getAvaliacao().name())
                    .correcao(h.getCorrecao())
                    .propriedadeId(h.getPropriedadeId())
                    .criadoEm(h.getCriadoEm())
                    .build();
        }
    }

    @Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
    public static class NovaMemoria {
        private String conteudo;
        private String tipo;
    }

    @Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
    public static class Feedback {
        private String avaliacao;
        private String correcao;
    }
}

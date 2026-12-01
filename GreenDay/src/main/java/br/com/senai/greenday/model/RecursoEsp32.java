package br.com.senai.greenday.model;

/** Recursos de leitura publicados pelo firmware oficial do GreenDay. */
public enum RecursoEsp32 {
    DADOS("dados"), STATUS("status"), REDE("rede"), SENSORES("sensores"), BOMBA("bomba"), DIAGNOSTICO("diagnostico");
    private final String caminho;
    RecursoEsp32(String caminho) { this.caminho = caminho; }
    public String getCaminho() { return caminho; }
    public static RecursoEsp32 de(String valor) {
        if (valor == null || valor.isBlank()) return DADOS;
        for (RecursoEsp32 recurso : values()) if (recurso.caminho.equalsIgnoreCase(valor.trim())) return recurso;
        throw new IllegalArgumentException("Recurso IoT desconhecido. Use dados, status, rede, sensores, bomba ou diagnostico.");
    }
}

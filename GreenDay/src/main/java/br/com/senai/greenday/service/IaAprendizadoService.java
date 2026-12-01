package br.com.senai.greenday.service;

import br.com.senai.greenday.dto.IaAprendizadoDTO;
import br.com.senai.greenday.exception.ResourceNotFoundException;
import br.com.senai.greenday.model.HistoricoIa;
import br.com.senai.greenday.model.MemoriaIa;
import br.com.senai.greenday.model.Usuario;
import br.com.senai.greenday.repository.HistoricoIaRepository;
import br.com.senai.greenday.repository.MemoriaIaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
public class IaAprendizadoService {

    private static final Pattern COMANDO_MEMORIZAR = Pattern.compile(
            "(?i)^\\s*(lembre[- ]se|lembre que|anote que|anotar que|guardar que|aprende que| memorizar)\\s*[:,-]?\\s*(.+)$");
    private static final Set<String> STOPWORDS = Set.of(
            "para", "com", "uma", "uns", "das", "dos", "que", "como", "quando", "onde", "minha", "meu",
            "seu", "sua", "nossa", "isso", "essa", "esse", "esta", "este", "pela", "pelo", "mais", "muito",
            "sobre", "tem", "tempo", "ainda", "pode", "deve", "sao", "são", "por", "aos", "ele", "ela");

    private final MemoriaIaRepository memoriaRepository;
    private final HistoricoIaRepository historicoRepository;

    public String extrairComandoMemorizar(String pergunta) {
        if (pergunta == null) return null;
        Matcher matcher = COMANDO_MEMORIZAR.matcher(pergunta.trim());
        if (!matcher.matches()) return null;
        String conteudo = matcher.group(2).trim();
        return conteudo.isEmpty() ? null : conteudo;
    }

    @Transactional
    public MemoriaIa guardarMemoria(Usuario usuario, Long propriedadeId, MemoriaIa.Tipo tipo,
                                    String conteudo, String perguntaOriginal) {
        String texto = conteudo == null ? "" : conteudo.trim().replaceAll("\\s+", " ");
        if (texto.isEmpty()) {
            throw new IllegalArgumentException("Informe o que o assistente deve lembrar.");
        }
        String normalizado = normalizar(texto);

        MemoriaIa existente = memoriaRepository
                .findByUsuarioIdAndAtivoTrueOrderByReforcosDescAtualizadoEmDesc(usuario.getId()).stream()
                .filter(m -> normalizado.equals(normalizar(m.getConteudo())))
                .findFirst().orElse(null);

        if (existente != null) {
            existente.setReforcos(existente.getReforcos() + 1);
            existente.setAtivo(true);
            return memoriaRepository.save(existente);
        }

        String titulo = texto.length() <= 90 ? texto : texto.substring(0, 87) + "...";
        return memoriaRepository.save(MemoriaIa.builder()
                .usuario(usuario)
                .propriedadeId(propriedadeId)
                .tipo(tipo)
                .titulo(titulo)
                .conteudo(texto)
                .perguntaOriginal(perguntaOriginal)
                .build());
    }

    @Transactional
    public HistoricoIa registrarTroca(Usuario usuario, Long propriedadeId, String pergunta,
                                      String resposta, String modelo) {
        return historicoRepository.save(HistoricoIa.builder()
                .usuario(usuario)
                .propriedadeId(propriedadeId)
                .pergunta(pergunta)
                .resposta(resposta)
                .modelo(modelo)
                .build());
    }

    @Transactional(readOnly = true)
    public String contextoAprendizado(Usuario usuario, String pergunta) {
        List<MemoriaIa> memorias = memoriaRepository
                .findByUsuarioIdAndAtivoTrueOrderByReforcosDescAtualizadoEmDesc(usuario.getId());
        List<HistoricoIa> historico = historicoRepository.findTop12ByUsuarioIdOrderByCriadoEmDesc(usuario.getId());

        if (memorias.isEmpty() && historico.isEmpty()) {
            return "";
        }

        StringBuilder contexto = new StringBuilder();
        contexto.append("APRENDIZADO COM O USO DO ASSISTENTE (memórias do próprio produtor):\n");

        List<MemoriaIa> relevantes = memorias.stream()
                .sorted(Comparator.comparingInt((MemoriaIa m) -> relevancia(m, pergunta))
                        .thenComparingInt(MemoriaIa::getReforcos).reversed())
                .limit(6)
                .toList();
        for (MemoriaIa memoria : relevantes) {
            contexto.append("??? [").append(memoria.getTipo()).append("] ")
                    .append(limitar(memoria.getConteudo(), 400));
            if (memoria.getReforcos() > 1) {
                contexto.append(" (refor�ada ").append(memoria.getReforcos()).append(" vezes)");
            }
            contexto.append("\n");
        }

        if (!historico.isEmpty()) {
            contexto.append("Conversas anteriores recentes (para manter continuidade):\n");
            List<HistoricoIa> ordemNatural = new ArrayList<>(historico);
            java.util.Collections.reverse(ordemNatural);
            for (HistoricoIa item : ordemNatural.stream().limit(6).toList()) {
                contexto.append("??? Pergunta: ").append(limitar(item.getPergunta(), 220))
                        .append(" | Resposta: ").append(limitar(item.getResposta(), 260));
                if (item.getAvaliacao() == HistoricoIa.Avaliacao.NEGATIVA && item.getCorrecao() != null) {
                    contexto.append(" | Corre��o do produtor: ").append(limitar(item.getCorrecao(), 220));
                }
                contexto.append("\n");
            }
        }

        contexto.append("\nRespeite sempre as memórias e corre��es acima. Se uma corre��o contradizer seu conhecimento geral, ")
                .append("prefira a corre��o do produtor e explique a ressalva com cautela.");
        return contexto.toString();
    }

    @Transactional
    public HistoricoIa registrarFeedback(Usuario usuario, Long historicoId,
                                         HistoricoIa.Avaliacao avaliacao, String correcao) {
        HistoricoIa item = historicoRepository.findByIdAndUsuarioId(historicoId, usuario.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Resposta n�o encontrada no histórico."));
        item.setAvaliacao(avaliacao);
        if (correcao != null && !correcao.isBlank()) {
            item.setCorrecao(correcao.trim());
        }
        historicoRepository.save(item);

        if (avaliacao == HistoricoIa.Avaliacao.POSITIVA) {
            guardarMemoria(usuario, item.getPropriedadeId(), MemoriaIa.Tipo.RESPOSTA_APROVADA,
                    "Pergunta: " + item.getPergunta() + " | Resposta considerada boa: " + item.getResposta(),
                    item.getPergunta());
        } else if (avaliacao == HistoricoIa.Avaliacao.NEGATIVA) {
            String texto = (correcao == null || correcao.isBlank())
                    ? "A resposta sobre '" + limitar(item.getPergunta(), 150) + "' n�o foi �til. Tenha mais cautela neste tema."
                    : "Corre��o do produtor: " + correcao.trim() + " (pergunta: " + limitar(item.getPergunta(), 150) + ")";
            guardarMemoria(usuario, item.getPropriedadeId(), MemoriaIa.Tipo.CORRECAO, texto, item.getPergunta());
        }
        return item;
    }

    @Transactional(readOnly = true)
    public List<IaAprendizadoDTO.Memoria> listarMemorias(Usuario usuario) {
        return memoriaRepository.findByUsuarioIdOrderByAtualizadoEmDesc(usuario.getId()).stream()
                .map(IaAprendizadoDTO.Memoria::fromEntity)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<IaAprendizadoDTO.Historico> listarHistorico(Usuario usuario) {
        return historicoRepository.findTop12ByUsuarioIdOrderByCriadoEmDesc(usuario.getId()).stream()
                .map(IaAprendizadoDTO.Historico::fromEntity)
                .toList();
    }

    @Transactional
    public void excluirMemoria(Usuario usuario, Long id) {
        MemoriaIa memoria = memoriaRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Mem�ria n�o encontrada."));
        if (memoria.getUsuario() == null || !memoria.getUsuario().getId().equals(usuario.getId())) {
            throw new ResourceNotFoundException("Mem�ria n�o encontrada.");
        }
        memoriaRepository.delete(memoria);
    }

    private int relevancia(MemoriaIa memoria, String pergunta) {
        if (pergunta == null) return 0;
        Set<String> tokensPergunta = tokens(pergunta);
        int pontos = 0;
        for (String token : tokens(memoria.getConteudo())) {
            if (tokensPergunta.contains(token)) pontos++;
        }
        if (memoria.getTipo() == MemoriaIa.Tipo.CORRECAO
                || memoria.getTipo() == MemoriaIa.Tipo.RESPOSTA_APROVADA) {
            pontos += 2;
        }
        if (memoria.getTipo() == MemoriaIa.Tipo.PREFERENCIA) {
            pontos += 1;
        }
        return pontos;
    }

    private Set<String> tokens(String texto) {
        Set<String> resultado = new LinkedHashSet<>();
        if (texto == null) return resultado;
        String semAcento = Normalizer.normalize(texto.toLowerCase(Locale.ROOT), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "");
        for (String parte : semAcento.split("[^a-z0-9]+")) {
            if (parte.length() >= 4 && !STOPWORDS.contains(parte)) resultado.add(parte);
        }
        return resultado;
    }

    private static String normalizar(String texto) {
        return Normalizer.normalize(texto.toLowerCase(Locale.ROOT), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").replaceAll("\\s+", " ").trim();
    }

    private static String limitar(String texto, int maximo) {
        if (texto == null) return "";
        return texto.length() <= maximo ? texto : texto.substring(0, maximo) + "...";
    }
}

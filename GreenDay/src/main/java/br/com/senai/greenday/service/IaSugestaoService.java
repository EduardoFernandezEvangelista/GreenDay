package br.com.senai.greenday.service;

import br.com.senai.greenday.dto.ConsultaIaDTO;
import br.com.senai.greenday.dto.IaSugestaoDTO;
import br.com.senai.greenday.model.Alerta;
import br.com.senai.greenday.model.Clima;
import br.com.senai.greenday.model.Cultura;
import br.com.senai.greenday.model.Irrigacao;
import br.com.senai.greenday.model.Propriedade;
import br.com.senai.greenday.model.Recomendacao;
import br.com.senai.greenday.model.Usuario;
import br.com.senai.greenday.repository.PropriedadeRepository;
import br.com.senai.greenday.repository.RecomendacaoRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Sugestões proativas: a IA cruza as culturas plantadas, o histórico de uso e
 * as medições da fazenda. Quando a IA não está disponível, regras locais mantêm
 * o sistema útil. As sugestões também são geradas automaticamente uma vez por dia.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class IaSugestaoService {

    private static final String CATEGORIA = "IA";
    private static final String PERGUNTA = """
            Com base nos dados da fazenda e nas conversas anteriores, gere de 3 a 5 sugestões práticas
            para o produtor. Responda somente linhas no formato SUGESTAO|<CATEGORIA>|<TITULO>|<DESCRICAO>,
            uma por linha, sem markdown. Use CATEGORIA entre IRRIGACAO, MANEJO, PRAGA, COLHEITA, IOT, CUSTO, OUTRO.
            Se houver risco real, acrescente também linhas ALERTA|<TIPO>|<SEVERIDADE>|<MENSAGEM>.
            Nunca invente dados e priorize o histórico e as correções do produtor.
            """;

    private final AssistenteContextoService contextoService;
    private final AssistenteIaService assistenteIaService;
    private final IaAprendizadoService aprendizadoService;
    private final PropriedadeService propriedadeService;
    private final PropriedadeRepository propriedadeRepository;
    private final CulturaService culturaService;
    private final SensorService sensorService;
    private final ClimaService climaService;
    private final IrrigacaoService irrigacaoService;
    private final AlertaService alertaService;
    private final RecomendacaoRepository recomendacaoRepository;

    @Transactional
    public List<IaSugestaoDTO> gerarESalvar(Long propriedadeId, Usuario usuario) {
        Propriedade propriedade = propriedadeService.buscarPorId(propriedadeId);
        List<IaSugestaoDTO> sugestoes = gerar(propriedade, usuario);

        recomendacaoRepository.deleteByPropriedadeIdAndCategoria(propriedadeId, CATEGORIA);
        for (IaSugestaoDTO sugestao : sugestoes) {
            String texto = "[" + sugestao.getTitulo() + "] " + sugestao.getDescricao();
            recomendacaoRepository.save(Recomendacao.builder()
                    .propriedade(propriedade)
                    .categoria(CATEGORIA)
                    .texto(limitar(texto, 1000))
                    .build());
        }
        return sugestoes;
    }

    public List<IaSugestaoDTO> gerar(Propriedade propriedade, Usuario usuario) {
        return gerar(propriedade, usuario, true);
    }

    /** Usada por relatórios: não cria alertas dentro de uma transação somente leitura. */
    public List<IaSugestaoDTO> gerarSemRegistrarAlertas(Propriedade propriedade) {
        return gerar(propriedade, null, false);
    }

    private List<IaSugestaoDTO> gerar(Propriedade propriedade, Usuario usuario, boolean registrarAlertas) {
        Long propriedadeId = propriedade.getId();
        StringBuilder contexto = new StringBuilder(contextoService.montarContexto(propriedade));
        if (usuario != null) {
            String aprendizado = aprendizadoService.contextoAprendizado(usuario, PERGUNTA);
            if (aprendizado != null && !aprendizado.isBlank()) {
                contexto.append("\n\n").append(aprendizado);
            }
        }

        List<IaSugestaoDTO> sugestoes = List.of();
        try {
            ConsultaIaDTO consulta = ConsultaIaDTO.builder()
                    .pergunta(PERGUNTA)
                    .propriedadeId(propriedadeId)
                    .build();
            String resposta = assistenteIaService.perguntar(consulta, contexto.toString()).getResposta();
            sugestoes = extrairSugestoes(resposta);
            if (registrarAlertas) registrarAlertas(propriedadeId, resposta);
        } catch (Exception erro) {
            log.info("Sugestões automáticas usando regras locais: {}", erro.getMessage());
        }
        return sugestoes.isEmpty() ? sugerirLocalmente(propriedadeId) : sugestoes;
    }

    @Scheduled(cron = "${greenday.ia.sugestoes-cron:0 0 7 * * *}")
    public void gerarAutomaticamente() {
        for (Long propriedadeId : propriedadeRepository.findAllIds()) {
            try {
                gerarESalvar(propriedadeId, null);
            } catch (Exception erro) {
                log.warn("Falha ao gerar sugestões da propriedade {}: {}", propriedadeId, erro.getMessage());
            }
        }
    }

    List<IaSugestaoDTO> extrairSugestoes(String resposta) {
        List<IaSugestaoDTO> sugestoes = new ArrayList<>();
        if (resposta == null) return sugestoes;
        for (String linha : resposta.split("\\R")) {
            String conteudo = linha.trim();
            if (!conteudo.startsWith("SUGESTAO|")) continue;
            String[] partes = conteudo.split("\\|", 4);
            if (partes.length < 4) continue;
            String titulo = partes[2].trim();
            String descricao = partes[3].trim();
            if (titulo.isBlank() || descricao.isBlank()) continue;
            sugestoes.add(IaSugestaoDTO.builder()
                    .categoria(limitar(partes[1].trim().toUpperCase(Locale.ROOT), 30))
                    .titulo(limitar(titulo, 120))
                    .descricao(limitar(descricao, 500))
                    .build());
            if (sugestoes.size() >= 5) break;
        }
        return sugestoes;
    }

    private void registrarAlertas(Long propriedadeId, String resposta) {
        for (AssistenteIaService.SugestaoAlerta sugestao : assistenteIaService.extrairAlertas(resposta)) {
            alertaService.criarSeNaoExistir(propriedadeId, sugestao.tipo(),
                    sugestao.severidade(), sugestao.mensagem());
        }
    }

    /** Fallback determinístico, também usado quando a IA não está configurada. */
    private List<IaSugestaoDTO> sugerirLocalmente(Long propriedadeId) {
        List<IaSugestaoDTO> sugestoes = new ArrayList<>();
        List<Cultura> culturas = culturaService.listarPorPropriedade(propriedadeId);
        Double umidade = sensorService.ultimaUmidadeSolo(propriedadeId).orElse(null);
        Clima clima = climaService.ultimoOuNull(propriedadeId);
        List<Irrigacao> irrigacoes = irrigacaoService.listarPorPropriedade(propriedadeId);

        if (umidade != null && umidade < 35d) {
            sugestoes.add(sugestao("IRRIGACAO", "Umidade do solo baixa",
                    "O solo está em " + String.format(Locale.ROOT, "%.1f", umidade)
                            + "%. Avalie antecipar a irrigação da cultura com maior necessidade hídrica."));
        } else if (umidade == null) {
            sugestoes.add(sugestao("IRRIGACAO", "Sensor de umidade sem leitura",
                    "Cadastre ou calibre um sensor de umidade do solo para melhorar as recomendações de irrigação."));
        }

        if (clima != null && clima.getPrecipitacaoMm() != null && clima.getPrecipitacaoMm() >= 5d) {
            sugestoes.add(sugestao("IRRIGACAO", "Chuva recente",
                    "Choveu " + String.format(Locale.ROOT, "%.1f", clima.getPrecipitacaoMm())
                            + " mm. Considere suspender irrigações programadas nas próximas 24 horas."));
        }

        boolean temAgendada = irrigacoes.stream().anyMatch(i ->
                i.getStatus() == Irrigacao.Status.AGENDADA || i.getStatus() == Irrigacao.Status.EM_ANDAMENTO);
        if (!temAgendada && !culturas.isEmpty()) {
            sugestoes.add(sugestao("MANEJO", "Sem irrigação programada",
                    "Não há irrigação agendada. A rotina automática do GreenDay pode planejar a próxima aplicação "
                            + "com base na cultura, no solo e no clima."));
        }

        if (!alertaService.listarNaoLidos(propriedadeId).isEmpty()) {
            sugestoes.add(sugestao("MANEJO", "Alertas pendentes",
                    "Existem alertas não lidos. Revise a página de alertas antes de tomar decisões de manejo."));
        }

        culturas.stream().limit(3).forEach(cultura -> {
            if (cultura.getPrevisaoColheita() != null) {
                sugestoes.add(sugestao("COLHEITA", "Colheita de " + cultura.getNome(),
                        "Previsão de colheita em " + cultura.getPrevisaoColheita()
                                + ". Confirme o ponto de maturação no campo e programe mão de obra e armazenagem."));
            }
        });

        if (sugestoes.isEmpty()) {
            sugestoes.add(sugestao("MANEJO", "Fazenda monitorada",
                    "Nenhum ponto crítico identificado com os dados atuais. Mantenha os sensores calibrados "
                            + "e registre o histórico de irrigações para melhorar as sugestões."));
        }
        return sugestoes;
    }

    private IaSugestaoDTO sugestao(String categoria, String titulo, String descricao) {
        return IaSugestaoDTO.builder().categoria(categoria).titulo(titulo).descricao(descricao).build();
    }

    public List<Recomendacao> listarSalvas(Long propriedadeId) {
        return recomendacaoRepository.findByPropriedadeIdOrderByGeradaEmDesc(propriedadeId);
    }

    private String limitar(String texto, int maximo) {
        return texto == null || texto.length() <= maximo ? texto : texto.substring(0, maximo);
    }
}

package br.com.senai.greenday.service;

import br.com.senai.greenday.model.HistoricoIa;
import br.com.senai.greenday.model.MemoriaIa;
import br.com.senai.greenday.model.Usuario;
import br.com.senai.greenday.repository.HistoricoIaRepository;
import br.com.senai.greenday.repository.MemoriaIaRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class IaAprendizadoServiceTest {

    private MemoriaIaRepository memoriaRepository;
    private HistoricoIaRepository historicoRepository;
    private IaAprendizadoService service;
    private Usuario usuario;

    @BeforeEach
    void setUp() {
        memoriaRepository = mock(MemoriaIaRepository.class);
        historicoRepository = mock(HistoricoIaRepository.class);
        service = new IaAprendizadoService(memoriaRepository, historicoRepository);
        usuario = Usuario.builder().id(1L).email("produtor@greenday.com").build();
        when(memoriaRepository.save(any())).thenAnswer(invocacao -> invocacao.getArgument(0));
        when(historicoRepository.save(any())).thenAnswer(invocacao -> invocacao.getArgument(0));
    }

    @Test
    void deveReconhecerComandoDeMemorizacao() {
        assertEquals("meu solo é argiloso",
                service.extrairComandoMemorizar("Lembre-se: meu solo é argiloso"));
        assertEquals("usar gotejamento",
                service.extrairComandoMemorizar("anote que usar gotejamento"));
        assertNull(service.extrairComandoMemorizar("Quando plantar milho?"));
    }

    @Test
    void deveReforcarMemoriaRepetidaEmVezDeDuplicar() {
        MemoriaIa existente = MemoriaIa.builder().id(3L).usuario(usuario)
                .tipo(MemoriaIa.Tipo.FATO).conteudo("meu solo é argiloso").reforcos(1).ativo(true).build();
        when(memoriaRepository.findByUsuarioIdAndAtivoTrueOrderByReforcosDescAtualizadoEmDesc(1L))
                .thenReturn(List.of(existente));

        MemoriaIa resultado = service.guardarMemoria(usuario, 7L, MemoriaIa.Tipo.FATO,
                "Meu solo é argiloso", null);

        assertEquals(3L, resultado.getId());
        assertEquals(2, resultado.getReforcos());
        verify(memoriaRepository, times(1)).save(any());
    }

    @Test
    void deveIncluirMemoriasECorrecoesNoContexto() {
        MemoriaIa memoria = MemoriaIa.builder().usuario(usuario).tipo(MemoriaIa.Tipo.PREFERENCIA)
                .conteudo("prefiro irrigação por gotejamento").reforcos(2).ativo(true).build();
        when(memoriaRepository.findByUsuarioIdAndAtivoTrueOrderByReforcosDescAtualizadoEmDesc(1L))
                .thenReturn(List.of(memoria));
        HistoricoIa troca = HistoricoIa.builder().usuario(usuario).pergunta("Como irrigar?")
                .resposta("Use aspersionado.").avaliacao(HistoricoIa.Avaliacao.NEGATIVA)
                .correcao("Aqui usamos gotejamento.").build();
        when(historicoRepository.findTop12ByUsuarioIdOrderByCriadoEmDesc(1L)).thenReturn(List.of(troca));

        String contexto = service.contextoAprendizado(usuario, "Como irrigar o milho?");

        assertTrue(contexto.contains("APRENDIZADO COM O USO"));
        assertTrue(contexto.contains("prefiro irrigação por gotejamento"));
        assertTrue(contexto.contains("reforçada 2 vezes"));
        assertTrue(contexto.contains("Aqui usamos gotejamento."));
    }

    @Test
    void deveGerarMemoriaDeCorrecaoAposFeedbackNegativo() {
        HistoricoIa troca = HistoricoIa.builder().id(9L).usuario(usuario).propriedadeId(7L)
                .pergunta("Qual o melhor plantio?").resposta("Plantio em janeiro.")
                .avaliacao(HistoricoIa.Avaliacao.SEM_AVALIACAO).build();
        when(historicoRepository.findByIdAndUsuarioId(9L, 1L)).thenReturn(java.util.Optional.of(troca));
        when(memoriaRepository.findByUsuarioIdAndAtivoTrueOrderByReforcosDescAtualizadoEmDesc(1L))
                .thenReturn(List.of());

        service.registrarFeedback(usuario, 9L, HistoricoIa.Avaliacao.NEGATIVA,
                "Aqui plantamos em outubro.");

        assertEquals(HistoricoIa.Avaliacao.NEGATIVA, troca.getAvaliacao());
        verify(memoriaRepository).save(argThat(m -> m.getTipo() == MemoriaIa.Tipo.CORRECAO
                && m.getConteudo().contains("Aqui plantamos em outubro.")));
    }
}

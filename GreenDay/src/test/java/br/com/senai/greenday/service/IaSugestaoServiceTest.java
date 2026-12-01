package br.com.senai.greenday.service;

import br.com.senai.greenday.dto.IaSugestaoDTO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(MockitoExtension.class)
class IaSugestaoServiceTest {

    @InjectMocks
    private IaSugestaoService iaSugestaoService;

    @Test
    void deveExtrairSugestoesNoFormatoDaIa() {
        String resposta = """
                SUGESTAO|IRRIGACAO|Umidade baixa|Avalie irrigar pela manhã.
                Texto livre que deve ser ignorado.
                SUGESTAO|CUSTO|Gasto de água|Volume estimado de 200.000 L.
                """;

        List<IaSugestaoDTO> sugestoes = iaSugestaoService.extrairSugestoes(resposta);

        assertEquals(2, sugestoes.size());
        assertEquals("IRRIGACAO", sugestoes.get(0).getCategoria());
        assertEquals("Umidade baixa", sugestoes.get(0).getTitulo());
        assertTrue(sugestoes.get(1).getDescricao().contains("200.000 L"));
    }

    @Test
    void deveIgnorarLinhasInvalidas() {
        List<IaSugestaoDTO> sugestoes = iaSugestaoService.extrairSugestoes("SUGESTAO|SOLO||Sem título");

        assertTrue(sugestoes.isEmpty());
    }
}

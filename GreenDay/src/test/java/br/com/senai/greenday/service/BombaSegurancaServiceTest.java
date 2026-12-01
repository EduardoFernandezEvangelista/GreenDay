package br.com.senai.greenday.service;

import br.com.senai.greenday.dto.ConsultaEsp32DTO;
import br.com.senai.greenday.model.Alerta;
import br.com.senai.greenday.model.Esp32;
import br.com.senai.greenday.model.Irrigacao;
import br.com.senai.greenday.model.Propriedade;
import br.com.senai.greenday.repository.Esp32Repository;
import br.com.senai.greenday.repository.IrrigacaoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BombaSegurancaServiceTest {

    @Mock
    private Esp32Repository esp32Repository;

    @Mock
    private Esp32Service esp32Service;

    @Mock
    private AlertaService alertaService;

    @Mock
    private IrrigacaoRepository irrigacaoRepository;

    @InjectMocks
    private BombaSegurancaService bombaSegurancaService;

    @BeforeEach
    void configurar() {
        ReflectionTestUtils.setField(bombaSegurancaService, "timeoutMinutos", 10);
    }

    private Esp32 dispositivoLigado() {
        return Esp32.builder()
                .id(5L)
                .apelido("Bomba principal")
                .propriedade(Propriedade.builder().id(1L).build())
                .bombaLigada(true)
                .bombaLigadaEm(LocalDateTime.now().minusMinutes(30))
                .build();
    }

    @Test
    void deveDesligarBombaAposTempoLimiteEGerarAlerta() {
        Esp32 dispositivo = dispositivoLigado();
        when(esp32Repository.findAllComPropriedade()).thenReturn(List.of(dispositivo));
        when(esp32Service.controlarBomba(1L, 5L, false))
                .thenReturn(ConsultaEsp32DTO.builder().online(true).build());
        when(irrigacaoRepository.findByStatusAndPropriedadeId(Irrigacao.Status.EM_ANDAMENTO, 1L))
                .thenReturn(List.of());

        bombaSegurancaService.verificarTempoLimite();

        verify(esp32Service).controlarBomba(1L, 5L, false);
        verify(alertaService).criarSeNaoExistir(eq(1L), eq(Alerta.Tipo.BOMBA_TEMPO_LIMITE),
                eq(Alerta.Severidade.ALTA), any());
        assertFalse(dispositivo.getBombaLigada());
    }

    @Test
    void deveGerarAlertaCriticoQuandoFalharComandoDeDesligamento() {
        Esp32 dispositivo = dispositivoLigado();
        when(esp32Repository.findAllComPropriedade()).thenReturn(List.of(dispositivo));
        when(esp32Service.controlarBomba(1L, 5L, false))
                .thenReturn(ConsultaEsp32DTO.builder().online(false).erro("sem conexão").build());
        when(irrigacaoRepository.findByStatusAndPropriedadeId(Irrigacao.Status.EM_ANDAMENTO, 1L))
                .thenReturn(List.of());

        bombaSegurancaService.verificarTempoLimite();

        verify(alertaService).criarSeNaoExistir(eq(1L), eq(Alerta.Tipo.BOMBA_FALHA),
                eq(Alerta.Severidade.CRITICA), any());
    }

    @Test
    void naoDeveDesligarBombaDentroDoTempoPermitido() {
        Esp32 dispositivo = dispositivoLigado();
        dispositivo.setBombaLigadaEm(LocalDateTime.now().minusMinutes(2));
        when(esp32Repository.findAllComPropriedade()).thenReturn(List.of(dispositivo));

        bombaSegurancaService.verificarTempoLimite();

        verify(esp32Service, org.mockito.Mockito.never()).controlarBomba(any(), any(), eq(false));
    }
}

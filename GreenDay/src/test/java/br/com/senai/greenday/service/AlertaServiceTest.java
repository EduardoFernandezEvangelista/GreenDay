package br.com.senai.greenday.service;

import br.com.senai.greenday.model.Alerta;
import br.com.senai.greenday.model.Propriedade;
import br.com.senai.greenday.repository.AlertaRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AlertaServiceTest {

    @Mock
    private AlertaRepository alertaRepository;

    @Mock
    private PropriedadeService propriedadeService;

    @InjectMocks
    private AlertaService alertaService;

    @Test
    void deveEvitarAlertaDuplicadoQuandoJaExisteNaoLido() {
        when(alertaRepository.existsByPropriedadeIdAndTipoAndLidoFalse(3L, Alerta.Tipo.SECA)).thenReturn(true);

        Alerta resultado = alertaService.criarSeNaoExistir(3L, Alerta.Tipo.SECA,
                Alerta.Severidade.ALTA, "Solo seco");

        assertNull(resultado);
        verify(alertaRepository, never()).save(any());
    }

    @Test
    void deveCriarAlertaDeUmidadeCritica() {
        when(alertaRepository.existsByPropriedadeIdAndTipoAndLidoFalse(3L, Alerta.Tipo.SECA)).thenReturn(false);
        when(propriedadeService.buscarPorId(3L)).thenReturn(Propriedade.builder().id(3L).build());

        alertaService.avaliarUmidadeSolo(3L, 12.0);

        ArgumentCaptor<Alerta> captor = ArgumentCaptor.forClass(Alerta.class);
        verify(alertaRepository).save(captor.capture());
        assertEquals(Alerta.Tipo.SECA, captor.getValue().getTipo());
        assertEquals(Alerta.Severidade.ALTA, captor.getValue().getSeveridade());
        assertTrue(captor.getValue().getMensagem().contains("12.0%"));
    }

    @Test
    void deveAvisarQuandoEsp32EstiverOffline() {
        when(alertaRepository.existsByPropriedadeIdAndTipoAndLidoFalse(3L, Alerta.Tipo.DISPOSITIVO_OFFLINE))
                .thenReturn(false);
        when(propriedadeService.buscarPorId(3L)).thenReturn(Propriedade.builder().id(3L).build());

        alertaService.avaliarConexaoIoT(3L, "Estufa 01", false, null, "sem resposta");

        ArgumentCaptor<Alerta> captor = ArgumentCaptor.forClass(Alerta.class);
        verify(alertaRepository).save(captor.capture());
        assertEquals(Alerta.Tipo.DISPOSITIVO_OFFLINE, captor.getValue().getTipo());
        assertEquals(Alerta.Severidade.ALTA, captor.getValue().getSeveridade());
        assertTrue(captor.getValue().getMensagem().contains("Estufa 01"));
    }

    @Test
    void deveAvisarQuandoTelemetriaEstiverAntiga() {
        when(alertaRepository.existsByPropriedadeIdAndTipoAndLidoFalse(3L, Alerta.Tipo.DISPOSITIVO_OFFLINE))
                .thenReturn(false);
        when(propriedadeService.buscarPorId(3L)).thenReturn(Propriedade.builder().id(3L).build());

        alertaService.avaliarConexaoIoT(3L, "Estufa 01", true, LocalDateTime.now().minusHours(2), null);

        ArgumentCaptor<Alerta> captor = ArgumentCaptor.forClass(Alerta.class);
        verify(alertaRepository).save(captor.capture());
        assertEquals(Alerta.Severidade.MEDIA, captor.getValue().getSeveridade());
        assertTrue(captor.getValue().getMensagem().contains("sem telemetria recente"));
    }
}

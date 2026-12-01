package br.com.senai.greenday.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import br.com.senai.greenday.model.Esp32;
import br.com.senai.greenday.model.Esp32Leitura;
import br.com.senai.greenday.repository.DadosSensorRepository;
import br.com.senai.greenday.repository.Esp32LeituraRepository;
import br.com.senai.greenday.repository.Esp32Repository;
import br.com.senai.greenday.repository.SensorRepository;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class Esp32MonitoramentoServiceTest {

    @Test
    void ultimasDeveMostrarSomenteUltimaLeituraValida() {
        Esp32Repository esp32Repository = mock(Esp32Repository.class);
        Esp32LeituraRepository leituraRepository = mock(Esp32LeituraRepository.class);
        SensorRepository sensorRepository = mock(SensorRepository.class);
        Esp32 dispositivo = Esp32.builder().id(1L).apelido("Orvalho").online(false).build();
        LocalDateTime falha = LocalDateTime.of(2026, 11, 23, 15, 29);
        LocalDateTime valida = LocalDateTime.of(2026, 11, 17, 15, 50);

        when(esp32Repository.findByPropriedadeId(9L)).thenReturn(List.of(dispositivo));
        when(sensorRepository.findByEsp32Id(1L)).thenReturn(List.of());
        when(leituraRepository.findFirstByEsp32IdOrderByColetadoEmDesc(1L))
                .thenReturn(Optional.of(Esp32Leitura.builder().online(false).coletadoEm(falha).build()));
        when(leituraRepository.findFirstByEsp32IdAndOnlineTrueOrderByColetadoEmDesc(1L))
                .thenReturn(Optional.of(Esp32Leitura.builder().online(true).coletadoEm(valida).build()));

        var service = new Esp32MonitoramentoService(esp32Repository, leituraRepository, sensorRepository,
                mock(DadosSensorRepository.class), mock(Esp32Service.class), mock(SensorService.class),
                mock(Esp32LeituraService.class), mock(AlertaService.class), new ObjectMapper());

        Map<String, Object> resumo = service.ultimas(9L).get(0);
        assertEquals(valida, resumo.get("coletadoEm"));
        assertEquals(false, resumo.get("online"));
    }

    @Test
    void ultimasSemContatoValidoNaoDeveMostrarData() {
        Esp32Repository esp32Repository = mock(Esp32Repository.class);
        Esp32LeituraRepository leituraRepository = mock(Esp32LeituraRepository.class);
        SensorRepository sensorRepository = mock(SensorRepository.class);
        when(esp32Repository.findByPropriedadeId(9L))
                .thenReturn(List.of(Esp32.builder().id(1L).online(false).build()));
        when(sensorRepository.findByEsp32Id(1L)).thenReturn(List.of());
        when(leituraRepository.findFirstByEsp32IdOrderByColetadoEmDesc(1L))
                .thenReturn(Optional.of(Esp32Leitura.builder().online(false)
                        .coletadoEm(LocalDateTime.of(2026, 11, 23, 15, 29)).build()));
        when(leituraRepository.findFirstByEsp32IdAndOnlineTrueOrderByColetadoEmDesc(1L))
                .thenReturn(Optional.empty());

        var service = new Esp32MonitoramentoService(esp32Repository, leituraRepository, sensorRepository,
                mock(DadosSensorRepository.class), mock(Esp32Service.class), mock(SensorService.class),
                mock(Esp32LeituraService.class), mock(AlertaService.class), new ObjectMapper());

        assertNull(service.ultimas(9L).get(0).get("coletadoEm"));
    }
}

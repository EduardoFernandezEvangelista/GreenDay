package br.com.senai.greenday;

import br.com.senai.greenday.exception.ResourceNotFoundException;
import br.com.senai.greenday.model.DadosSensor;
import br.com.senai.greenday.model.Esp32;
import br.com.senai.greenday.model.Propriedade;
import br.com.senai.greenday.model.Sensor;
import br.com.senai.greenday.repository.DadosSensorRepository;
import br.com.senai.greenday.repository.SensorRepository;
import br.com.senai.greenday.service.PropriedadeService;
import br.com.senai.greenday.service.SensorService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SensorServiceTest {

    @Mock
    private SensorRepository sensorRepository;

    @Mock
    private DadosSensorRepository dadosSensorRepository;

    @Mock
    private PropriedadeService propriedadeService;

    @Mock
    private br.com.senai.greenday.service.Esp32Service esp32Service;


    @InjectMocks
    private SensorService sensorService;

    @Test
    void deveCriarSensorVinculadoAPropriedade() {
        Propriedade propriedade = Propriedade.builder().id(10L).build();
        Sensor sensor = Sensor.builder().nome("Umidade solo 1").tipo(Sensor.Tipo.UMIDADE_SOLO).build();

        when(propriedadeService.buscarPorId(10L)).thenReturn(propriedade);
        when(sensorRepository.save(any(Sensor.class))).thenAnswer(inv -> inv.getArgument(0));

        Sensor resultado = sensorService.criar(10L, sensor);

        assertEquals(propriedade, resultado.getPropriedade());
        verify(sensorRepository).save(sensor);
    }

    @Test
    void deveCriarSensorERegistrarLeituraRecebidaDoEsp32() {
        Propriedade propriedade = Propriedade.builder().id(10L).build();
        Esp32 dispositivo = Esp32.builder().id(20L).apelido("Estufa 01").propriedade(propriedade).build();

        when(esp32Service.buscarDaPropriedade(20L, 10L)).thenReturn(dispositivo);
        when(propriedadeService.buscarPorId(10L)).thenReturn(propriedade);
        when(sensorRepository.findFirstByEsp32IdAndTipo(20L, Sensor.Tipo.UMIDADE_SOLO)).thenReturn(Optional.empty());
        when(sensorRepository.save(any(Sensor.class))).thenAnswer(inv -> inv.getArgument(0));
        when(dadosSensorRepository.save(any(DadosSensor.class))).thenAnswer(inv -> inv.getArgument(0));

        sensorService.registrarLeituraIoT(20L, 10L, Sensor.Tipo.UMIDADE_SOLO, 42.5, null);

        org.mockito.ArgumentCaptor<Sensor> sensorCaptor = org.mockito.ArgumentCaptor.forClass(Sensor.class);
        verify(sensorRepository).save(sensorCaptor.capture());
        Sensor sensorCriado = sensorCaptor.getValue();
        assertEquals("Umidade do solo - Estufa 01", sensorCriado.getNome());
        assertEquals(Sensor.Tipo.UMIDADE_SOLO, sensorCriado.getTipo());
        assertEquals("%", sensorCriado.getUnidadeMedida());
        assertEquals(dispositivo, sensorCriado.getEsp32());

        org.mockito.ArgumentCaptor<DadosSensor> leituraCaptor = org.mockito.ArgumentCaptor.forClass(DadosSensor.class);
        verify(dadosSensorRepository).save(leituraCaptor.capture());
        assertEquals(42.5, leituraCaptor.getValue().getValor());
        assertEquals(sensorCriado, leituraCaptor.getValue().getSensor());
    }

    @Test
    void deveRetornarUltimaLeituraDoSensorDentroDaPropriedade() {
        Propriedade propriedade = Propriedade.builder().id(10L).build();
        Sensor sensor = Sensor.builder().id(5L).propriedade(propriedade).build();
        DadosSensor leitura = DadosSensor.builder().sensor(sensor).valor(33.0).build();

        when(sensorRepository.findByIdAndPropriedadeId(5L, 10L)).thenReturn(Optional.of(sensor));
        when(dadosSensorRepository.findFirstBySensorIdOrderByMedidoEmDesc(5L)).thenReturn(Optional.of(leitura));

        Optional<Double> resultado = sensorService.ultimaLeitura(10L, 5L);

        assertTrue(resultado.isPresent());
        assertEquals(33.0, resultado.get());
    }

    @Test
    void naoDeveAcessarLeiturasDeSensorForaDaPropriedade() {
        when(sensorRepository.findByIdAndPropriedadeId(5L, 20L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> sensorService.historico(20L, 5L));

        verifyNoInteractions(dadosSensorRepository);
    }
}

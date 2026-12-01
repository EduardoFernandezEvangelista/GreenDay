package br.com.senai.greenday.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import br.com.senai.greenday.dto.ConsultaEsp32DTO;
import br.com.senai.greenday.dto.Esp32EntradaDTO;
import br.com.senai.greenday.model.Esp32;
import br.com.senai.greenday.model.Propriedade;
import br.com.senai.greenday.model.Sensor;
import br.com.senai.greenday.repository.DadosSensorRepository;
import br.com.senai.greenday.repository.Esp32Repository;
import br.com.senai.greenday.repository.SensorRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class Esp32ServiceTest {

    private Esp32Repository repository;
    private PropriedadeService propriedadeService;
    private SensorRepository sensorRepository;
    private DadosSensorRepository dadosSensorRepository;
    private Propriedade propriedade;

    @BeforeEach
    void setUp() {
        repository = mock(Esp32Repository.class);
        propriedadeService = mock(PropriedadeService.class);
        sensorRepository = mock(SensorRepository.class);
        dadosSensorRepository = mock(DadosSensorRepository.class);
        propriedade = Propriedade.builder().id(9L).nome("Fazenda Teste").build();
        when(propriedadeService.buscarPorId(9L)).thenReturn(propriedade);
    }

    private Esp32Service serviceComStatus(ConsultaEsp32DTO status) {
        return new Esp32Service(repository, propriedadeService, sensorRepository,
                dadosSensorRepository, null, new ObjectMapper(), "token-teste") {
            @Override
            ConsultaEsp32DTO consultarStatus(String ip) {
                return status;
            }
        };
    }

    @Test
    void deveReconhecerEsp32AtivoNoCadastro() {
        LocalDateTime agora = LocalDateTime.of(2026, 11, 24, 10, 0);
        ConsultaEsp32DTO status = ConsultaEsp32DTO.builder().online(true).consultadoEm(agora)
                .dados(Map.of("dispositivo", "Orvalho", "modoOperacao", "MANUAL",
                        "statusBomba", "LIGADA", "firmwareVersao", "1.2")).build();
        when(repository.save(any(Esp32.class))).thenAnswer(invocacao -> invocacao.getArgument(0));

        Esp32 salvo = serviceComStatus(status).registrar(9L, entrada("ESTUFA-01", "192.168.1.50", "Estufa"));

        assertTrue(salvo.isOnline());
        assertEquals(agora, salvo.getUltimoContato());
        assertNull(salvo.getUltimoErroIoT());
        assertEquals("MANUAL", salvo.getModoOperacao());
        assertEquals(Boolean.TRUE, salvo.getBombaLigada());
        assertEquals("1.2", salvo.getFirmwareVersao());
    }

    @Test
    void deveSalvarMesmoQuandoEsp32AindaNaoRespondeu() {
        ConsultaEsp32DTO status = ConsultaEsp32DTO.builder().online(false)
                .erro("O ESP32 não respondeu.").build();
        when(repository.save(any(Esp32.class))).thenAnswer(invocacao -> invocacao.getArgument(0));

        Esp32 salvo = serviceComStatus(status).registrar(9L, entrada("ESTUFA-02", "10.0.0.5", "Estufa 2"));

        assertFalse(salvo.isOnline());
        assertEquals("10.0.0.5", salvo.getEnderecoIp());
        assertNotNull(salvo.getUltimoErroIoT());
        assertTrue(salvo.getUltimoErroIoT().contains("reconhecerá"));
    }

    @Test
    void deveReaproveitarCadastroPeloCodigoSemDuplicar() {
        when(repository.save(any(Esp32.class))).thenAnswer(invocacao -> invocacao.getArgument(0));
        Esp32 existente = Esp32.builder().id(42L).codigoDispositivo("ESTUFA-01")
                .enderecoIp("192.168.1.50").propriedade(propriedade).build();
        when(repository.findByCodigoDispositivo("ESTUFA-01")).thenReturn(Optional.of(existente));

        Esp32 salvo = serviceComStatus(ConsultaEsp32DTO.builder().online(true).build())
                .registrar(9L, entrada("ESTUFA-01", "192.168.1.99", "Nova estufa"));

        assertEquals(42L, salvo.getId());
        assertEquals("192.168.1.99", salvo.getEnderecoIp());
        assertEquals("Nova estufa", salvo.getApelido());
        verify(repository, never()).findByEnderecoIp(anyString());
    }

    @Test
    void deveReaproveitarCadastroPeloIpQuandoCodigoMudou() {
        when(repository.save(any(Esp32.class))).thenAnswer(invocacao -> invocacao.getArgument(0));
        Esp32 existente = Esp32.builder().id(7L).codigoDispositivo("ANTIGO")
                .enderecoIp("192.168.1.50").propriedade(propriedade).build();
        when(repository.findByCodigoDispositivo("NOVO")).thenReturn(Optional.empty());
        when(repository.findByEnderecoIp("192.168.1.50")).thenReturn(List.of(existente));

        Esp32 salvo = serviceComStatus(ConsultaEsp32DTO.builder().online(true).build())
                .registrar(9L, entrada("NOVO", "192.168.1.50", "Estufa"));

        assertEquals(7L, salvo.getId());
        assertEquals("NOVO", salvo.getCodigoDispositivo());
    }

    @Test
    void deveRecusarDispositivoDeOutraPropriedade() {
        Propriedade outra = Propriedade.builder().id(3L).build();
        when(repository.findByCodigoDispositivo("ESTUFA-01")).thenReturn(Optional.of(
                Esp32.builder().id(1L).codigoDispositivo("ESTUFA-01")
                        .enderecoIp("192.168.1.50").propriedade(outra).build()));

        IllegalStateException erro = assertThrows(IllegalStateException.class,
                () -> serviceComStatus(null).registrar(9L, entrada("ESTUFA-01", "192.168.1.50", "Estufa")));

        assertTrue(erro.getMessage().contains("outra propriedade"));
        verify(repository, never()).save(any());
    }

    @Test
    void deveExcluirDispositivoJuntoComSensoresEHistorico() {
        Esp32 dispositivo = Esp32.builder().id(5L).codigoDispositivo("ESTUFA-01")
                .enderecoIp("192.168.1.50").propriedade(propriedade).build();
        Sensor sensor = Sensor.builder().id(11L).tipo(Sensor.Tipo.UMIDADE_SOLO).build();
        when(repository.findByIdAndPropriedadeId(5L, 9L)).thenReturn(Optional.of(dispositivo));
        when(sensorRepository.findByEsp32Id(5L)).thenReturn(List.of(sensor));

        serviceComStatus(null).excluir(9L, 5L);

        verify(dadosSensorRepository).excluirPorSensor(11L);
        verify(sensorRepository).delete(sensor);
        verify(repository).delete(dispositivo);
    }

    @Test
    void deveExigirIpPrivado() {
        Esp32Service service = serviceComStatus(null);
        assertThrows(IllegalArgumentException.class,
                () -> service.registrar(9L, entrada("ESTUFA-01", "8.8.8.8", "Estufa")));
        assertThrows(IllegalArgumentException.class,
                () -> service.registrar(9L, entrada("ESTUFA-01", null, "Estufa")));
        verifyNoInteractions(repository);
    }

    private Esp32EntradaDTO entrada(String codigo, String ip, String apelido) {
        Esp32EntradaDTO dados = new Esp32EntradaDTO();
        dados.setCodigoDispositivo(codigo);
        dados.setEnderecoIp(ip);
        dados.setApelido(apelido);
        return dados;
    }
}

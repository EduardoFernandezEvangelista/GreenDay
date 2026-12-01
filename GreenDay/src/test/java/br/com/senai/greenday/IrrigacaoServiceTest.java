package br.com.senai.greenday;

import br.com.senai.greenday.model.Clima;
import br.com.senai.greenday.model.Irrigacao;
import br.com.senai.greenday.model.Propriedade;
import br.com.senai.greenday.repository.IrrigacaoRepository;
import br.com.senai.greenday.service.IrrigacaoService;
import br.com.senai.greenday.service.CulturaService;
import br.com.senai.greenday.service.PropriedadeService;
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
class IrrigacaoServiceTest {

    @Mock
    private IrrigacaoRepository irrigacaoRepository;

    @Mock
    private PropriedadeService propriedadeService;

    @Mock
    private CulturaService culturaService;

    @InjectMocks
    private IrrigacaoService irrigacaoService;

    @Test
    void deveAgendarIrrigacaoComStatusAgendadaEVolumeEstimado() {
        Propriedade propriedade = Propriedade.builder().id(1L).build();
        br.com.senai.greenday.model.Cultura cultura = br.com.senai.greenday.model.Cultura.builder()
                .id(7L).areaOcupadaHectares(2.0).build();
        var dados = new br.com.senai.greenday.dto.IrrigacaoEntradaDTO(
                7L, java.time.LocalDateTime.now().plusHours(2), 10.0, "teste", false);

        when(propriedadeService.buscarPorId(1L)).thenReturn(propriedade);
        when(culturaService.buscarDaPropriedade(7L, 1L)).thenReturn(cultura);
        when(irrigacaoRepository.save(any(Irrigacao.class))).thenAnswer(inv -> inv.getArgument(0));

        Irrigacao resultado = irrigacaoService.agendar(1L, dados);

        assertEquals(Irrigacao.Status.AGENDADA, resultado.getStatus());
        assertEquals(propriedade, resultado.getPropriedade());
        assertEquals(cultura, resultado.getCultura());
        assertEquals(200_000.0, resultado.getVolumeEstimadoLitros());
    }

    @Test
    void deveExigirCulturaNoAgendamento() {
        var dados = new br.com.senai.greenday.dto.IrrigacaoEntradaDTO(
                null, java.time.LocalDateTime.now().plusHours(2), 10.0, null, false);
        when(propriedadeService.buscarPorId(1L)).thenReturn(Propriedade.builder().id(1L).build());

        assertThrows(IllegalArgumentException.class, () -> irrigacaoService.agendar(1L, dados));
        verify(irrigacaoRepository, never()).save(any());
    }

    @Test
    void deveAgendarIrrigacaoSomenteComCulturaDaMesmaPropriedade() {
        Propriedade propriedade = Propriedade.builder().id(1L).build();
        var cultura = br.com.senai.greenday.model.Cultura.builder().id(7L).areaOcupadaHectares(1.0).build();
        var dados = new br.com.senai.greenday.dto.IrrigacaoEntradaDTO(
                7L, java.time.LocalDateTime.now().plusHours(2), 5.0, null, false);

        when(propriedadeService.buscarPorId(1L)).thenReturn(propriedade);
        when(culturaService.buscarDaPropriedade(7L, 1L)).thenReturn(cultura);
        when(irrigacaoRepository.save(any(Irrigacao.class))).thenAnswer(inv -> inv.getArgument(0));

        Irrigacao resultado = irrigacaoService.agendar(1L, dados);

        assertEquals(propriedade, resultado.getPropriedade());
        assertEquals(cultura, resultado.getCultura());
        verify(culturaService).buscarDaPropriedade(7L, 1L);
    }

    @Test
    void deveConcluirIrrigacaoComVolumeInformado() {
        Irrigacao irrigacao = Irrigacao.builder().id(3L).status(Irrigacao.Status.EM_ANDAMENTO).build();
        when(irrigacaoRepository.findByIdAndPropriedadeId(3L, 1L)).thenReturn(Optional.of(irrigacao));
        when(irrigacaoRepository.save(any(Irrigacao.class))).thenAnswer(inv -> inv.getArgument(0));

        Irrigacao resultado = irrigacaoService.concluir(1L, 3L, 150.0);

        assertEquals(Irrigacao.Status.CONCLUIDA, resultado.getStatus());
        assertEquals(150.0, resultado.getVolumeLitros());
        assertNotNull(resultado.getFim());
    }

    @Test
    void deveImpedirConclusaoDeIrrigacaoNaoEmAndamento() {
        Irrigacao irrigacao = Irrigacao.builder().id(3L).status(Irrigacao.Status.AGENDADA).build();
        when(irrigacaoRepository.findByIdAndPropriedadeId(3L, 1L)).thenReturn(Optional.of(irrigacao));

        assertThrows(IllegalStateException.class,
                () -> irrigacaoService.concluir(1L, 3L, 150.0));
        verify(irrigacaoRepository, never()).save(any());
    }

    @Test
    void deveCancelarIrrigacaoAgendada() {
        Irrigacao irrigacao = Irrigacao.builder().id(4L).status(Irrigacao.Status.AGENDADA).build();
        when(irrigacaoRepository.findByIdAndPropriedadeId(4L, 1L)).thenReturn(Optional.of(irrigacao));
        when(irrigacaoRepository.save(any(Irrigacao.class))).thenAnswer(inv -> inv.getArgument(0));

        Irrigacao resultado = irrigacaoService.cancelar(1L, 4L);

        assertEquals(Irrigacao.Status.CANCELADA, resultado.getStatus());
    }

    @Test
    void deveCalcularVolumeLitrosPelaLaminaEArea() {
        assertEquals(200_000d, irrigacaoService.calcularVolumeLitros(2.0, 10.0));
    }

    @Test
    void deveSugerirHorarioComBaseNoClimaEUmidade() {
        Clima quenteEVentoso = Clima.builder().temperaturaCelsius(32.0)
                .velocidadeVentoKmh(25.0).precipitacaoMm(0.0).build();
        String recomendacao = irrigacaoService.recomendarHorario(quenteEVentoso, 35.0);

        assertTrue(recomendacao.contains("05h-08h"));
        assertTrue(recomendacao.contains("25.0 km/h"));

        String comChuva = irrigacaoService.recomendarHorario(
                Clima.builder().precipitacaoMm(8.0).build(), 35.0);
        assertTrue(comChuva.contains("Não irrigar hoje"));

        String soloUmido = irrigacaoService.recomendarHorario(null, 80.0);
        assertTrue(soloUmido.contains("Aguardar"));
    }
}

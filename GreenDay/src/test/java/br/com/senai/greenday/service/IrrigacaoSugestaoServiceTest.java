package br.com.senai.greenday.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import br.com.senai.greenday.dto.SugestaoIrrigacaoDTO;
import br.com.senai.greenday.model.CatalogoCultura;
import br.com.senai.greenday.model.Clima;
import br.com.senai.greenday.model.Cultura;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class IrrigacaoSugestaoServiceTest {

    private CulturaService culturaService;
    private IrrigacaoService irrigacaoService;
    private SensorService sensorService;
    private ClimaService climaService;
    private IrrigacaoSugestaoService service;

    @BeforeEach
    void setUp() {
        culturaService = mock(CulturaService.class);
        irrigacaoService = mock(IrrigacaoService.class);
        sensorService = mock(SensorService.class);
        climaService = mock(ClimaService.class);
        when(irrigacaoService.calcularVolumeLitros(anyDouble(), anyDouble())).thenAnswer(invocacao ->
                invocacao.getArgument(0, Double.class) * 10000d * invocacao.getArgument(1, Double.class));
        when(sensorService.ultimaUmidadeSolo(1L)).thenReturn(Optional.empty());
        when(climaService.ultimoOuNull(1L)).thenReturn(null);
        service = new IrrigacaoSugestaoService(culturaService, irrigacaoService, sensorService,
                climaService, null, new ObjectMapper(), "", "modelo", "https://exemplo");
    }

    @Test
    void deveCalcularLaminaPelaReferenciaAnualDaCultura() {
        Cultura cultura = Cultura.builder().nome("Café arábica").areaOcupadaHectares(4.0)
                .catalogoCultura(CatalogoCultura.builder()
                        .aguaCicloMinMm(1200.0).aguaCicloMaxMm(1800.0)
                        .unidadeAguaReferencia("mm/ano").build())
                .build();

        SugestaoIrrigacaoDTO sugestao = service.calcular(1L, cultura);

        assertEquals(62.5, sugestao.getLaminaMilimetros());
        assertEquals(4d * 10000d * 62.5d, sugestao.getVolumeEstimadoLitros());
        assertEquals("CÁLCULO", sugestao.getFonte());
        assertTrue(sugestao.getJustificativa().contains("12 meses"));
    }

    @Test
    void deveReduzirLaminaQuandoSoloEstaUmidoOuChoveu() {
        when(sensorService.ultimaUmidadeSolo(1L)).thenReturn(Optional.of(80.0));
        when(climaService.ultimoOuNull(1L)).thenReturn(Clima.builder().precipitacaoMm(12.0).build());
        Cultura cultura = Cultura.builder().nome("Milho").areaOcupadaHectares(2.0)
                .catalogoCultura(CatalogoCultura.builder()
                        .aguaCicloMinMm(400.0).aguaCicloMaxMm(600.0)
                        .unidadeAguaReferencia("mm/ciclo").cicloMedioDias(120).build())
                .build();

        SugestaoIrrigacaoDTO sugestao = service.calcular(1L, cultura);

        assertTrue(sugestao.getLaminaMilimetros() < 25d);
        assertTrue(sugestao.getJustificativa().contains("solo úmido"));
        assertTrue(sugestao.getJustificativa().contains("chuva recente"));
    }

    @Test
    void deveExtrairSugestaoDaIa() {
        var sugestao = service.extrairSugestao("Texto livre\nLAMINA|32.5|Solo seco e sem chuva");

        assertNotNull(sugestao);
        assertEquals(32.5, sugestao.lamina());
        assertEquals("Solo seco e sem chuva", sugestao.justificativa());
    }
}

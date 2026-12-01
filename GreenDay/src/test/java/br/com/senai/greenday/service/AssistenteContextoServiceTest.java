package br.com.senai.greenday.service;

import br.com.senai.greenday.model.Alerta;
import br.com.senai.greenday.model.CatalogoCultura;
import br.com.senai.greenday.model.Clima;
import br.com.senai.greenday.model.Cultura;
import br.com.senai.greenday.model.DadosSensor;
import br.com.senai.greenday.model.Irrigacao;
import br.com.senai.greenday.model.Propriedade;
import br.com.senai.greenday.model.Praga;
import br.com.senai.greenday.model.RegiaoAgricola;
import br.com.senai.greenday.model.Sensor;
import br.com.senai.greenday.model.ZoneamentoAgricola;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class AssistenteContextoServiceTest {

    private AssistenteContextoService service;
    private CulturaService culturaService;
    private SensorService sensorService;
    private ClimaService climaService;
    private IrrigacaoService irrigacaoService;
    private AlertaService alertaService;
    private Esp32MonitoramentoService esp32MonitoramentoService;
    private CatalogoCulturaService catalogoCulturaService;
    private PragaService pragaService;
    private RegiaoAgricolaService regiaoAgricolaService;
    private ZoneamentoAgricolaService zoneamentoAgricolaService;

    @BeforeEach
    void setUp() {
        culturaService = mock(CulturaService.class);
        sensorService = mock(SensorService.class);
        climaService = mock(ClimaService.class);
        irrigacaoService = mock(IrrigacaoService.class);
        alertaService = mock(AlertaService.class);
        esp32MonitoramentoService = mock(Esp32MonitoramentoService.class);
        catalogoCulturaService = mock(CatalogoCulturaService.class);
        pragaService = mock(PragaService.class);
        regiaoAgricolaService = mock(RegiaoAgricolaService.class);
        zoneamentoAgricolaService = mock(ZoneamentoAgricolaService.class);
        service = new AssistenteContextoService(culturaService, sensorService, climaService,
                irrigacaoService, alertaService, esp32MonitoramentoService, catalogoCulturaService,
                pragaService, regiaoAgricolaService, zoneamentoAgricolaService);
    }

    @Test
    void deveRetornarContextoVazioQuandoNaoHaFazenda() {
        assertEquals("", service.montarContexto(null));
        assertEquals("", service.montarContexto(Propriedade.builder().build()));
    }

    @Test
    void deveIncluirDadosCadastradosNoContexto() {
        Propriedade propriedade = Propriedade.builder()
                .id(3L).nome("Fazenda Sol").cidade("Goi?nia").uf("GO").areaHectares(120.0).build();

        when(culturaService.listarPorPropriedade(3L)).thenReturn(List.of(
                Cultura.builder().nome("Milho").dataPlantio(LocalDate.of(2026, 2, 10)).build()));
        when(catalogoCulturaService.listarPorUf("GO")).thenReturn(List.of(
                CatalogoCultura.builder().nome("Soja").build()));
        when(climaService.ultimoOuNull(3L)).thenReturn(Clima.builder()
                .temperaturaCelsius(28.5).descricao("Nublado")
                .coletadoEm(LocalDateTime.of(2026, 11, 23, 10, 30)).build());
        when(sensorService.ultimaLeitura(eq(3L), eq(Sensor.Tipo.UMIDADE_SOLO))).thenReturn(
                Optional.of(DadosSensor.builder().valor(42.0)
                        .medidoEm(LocalDateTime.of(2026, 11, 23, 10, 0)).build()));
        when(irrigacaoService.listarPorPropriedade(3L)).thenReturn(List.of(
                Irrigacao.builder().status(Irrigacao.Status.AGENDADA)
                        .programadaPara(LocalDateTime.of(2026, 11, 24, 6, 0))
                        .laminaMilimetros(12.0).build()));
        when(alertaService.listarNaoLidos(3L)).thenReturn(List.of(
                Alerta.builder().severidade(Alerta.Severidade.ALTA).tipo(Alerta.Tipo.SECA)
                        .mensagem("Umidade baixa").build()));
        when(esp32MonitoramentoService.ultimas(3L)).thenReturn(List.of(
                Map.of("apelido", "ESP32-1", "online", true, "umidadeSolo", 41.0)));

        String contexto = service.montarContexto(propriedade);

        assertTrue(contexto.contains("Fazenda Sol"));
        assertTrue(contexto.contains("Goi?nia/GO"));
        assertTrue(contexto.contains("Milho"));
        assertTrue(contexto.contains("Soja"));
        assertTrue(contexto.contains("Nublado"));
        assertTrue(contexto.contains("Umidade do solo: 42 %"));
        assertTrue(contexto.contains("12 mm"));
        assertTrue(contexto.contains("Umidade baixa"));
        assertTrue(contexto.contains("ESP32-1"));
        verify(sensorService, times(Sensor.Tipo.values().length)).ultimaLeitura(eq(3L), any(Sensor.Tipo.class));
    }

    @Test
    void deveIncluirRegiaoZoneamentoEPragasDasCulturasPlantadas() {
        Propriedade propriedade = Propriedade.builder().id(4L).nome("Fazenda Centro").uf("GO").build();
        when(culturaService.listarPorPropriedade(4L)).thenReturn(List.of(
                Cultura.builder().nome("Milho")
                        .catalogoCultura(CatalogoCultura.builder().codigo("MILHO").nome("Milho").build())
                        .build()));
        when(regiaoAgricolaService.buscarPorUf("GO")).thenReturn(Optional.of(
                RegiaoAgricola.builder().uf("GO").regiao("Centro-Oeste")
                        .climaPredominante("Tropical de altitude")
                        .temperaturaMediaC(24.0).precipitacaoAnualMm(1600.0).build()));
        when(zoneamentoAgricolaService.buscar("GO", "MILHO")).thenReturn(Optional.of(
                ZoneamentoAgricola.builder().uf("GO").culturaNome("Milho")
                        .mesInicio(10).mesFim(12).cicloMedioDias(120).build()));
        when(pragaService.listarPorCulturas(eq(List.of("MILHO")))).thenReturn(List.of(
                Praga.builder().nome("Enfezamento do milho").categoria(Praga.Categoria.DOENCA)
                        .sintomas("Plantas an?s e folhas avermelhadas")
                        .manejoIntegrado("Controle da cigarrinha e uso de h?bridos resistentes").build()));

        String contexto = service.montarContexto(propriedade);

        assertTrue(contexto.contains("Regi?o agr?cola (GO): Centro-Oeste"));
        assertTrue(contexto.contains("Tropical de altitude"));
        assertTrue(contexto.contains("Janelas de plantio no banco (GO)"));
        assertTrue(contexto.contains("outubro a dezembro"));
        assertTrue(contexto.contains("Enfezamento do milho"));
        assertTrue(contexto.contains("Controle da cigarrinha"));
    }

    @Test
    void deveIncluirCalculosDeAguaColheitaConexaoEPendencias() {
        Propriedade propriedade = Propriedade.builder().id(5L).nome("Fazenda C?lculo")
                .uf("GO").areaHectares(100.0).build();
        CatalogoCultura catalogo = CatalogoCultura.builder().codigo("SOJA").nome("Soja")
                .aguaCicloMinMm(400.0).aguaCicloMaxMm(600.0)
                .unidadeAguaReferencia("mm/ciclo").cicloMedioDias(120).build();
        when(culturaService.listarPorPropriedade(5L)).thenReturn(List.of(
                Cultura.builder().nome("Soja").catalogoCultura(catalogo)
                        .dataPlantio(LocalDate.of(2026, 10, 1))
                        .previsaoColheita(LocalDate.of(2026, 12, 1))
                        .areaOcupadaHectares(10.0).build()));
        when(irrigacaoService.calcularVolumeLitros(10.0, 400.0)).thenReturn(4_000_000d);
        when(irrigacaoService.calcularVolumeLitros(10.0, 600.0)).thenReturn(6_000_000d);
        when(irrigacaoService.recomendarHorario(any(), any())).thenReturn("Irrigar pela manh? cedo");
        when(irrigacaoService.listarPorPropriedade(5L)).thenReturn(List.of(
                Irrigacao.builder().status(Irrigacao.Status.CONCLUIDA).volumeLitros(1_000_000d).build(),
                Irrigacao.builder().status(Irrigacao.Status.AGENDADA).volumeEstimadoLitros(500_000d).build()));
        when(esp32MonitoramentoService.ultimas(5L)).thenReturn(List.of(Map.of(
                "apelido", "ESP32-1", "online", false,
                "ultimoContato", LocalDateTime.now().minusHours(2), "ultimoErroIoT", "sem resposta")));
        when(climaService.ultimoOuNull(5L)).thenReturn(null);
        when(sensorService.ultimaUmidadeSolo(5L)).thenReturn(Optional.of(30.0));

        String contexto = service.montarContexto(propriedade);

        assertTrue(contexto.contains("Planejamento de ?gua"));
        assertTrue(contexto.contains("4000 a 6000 m?"));
        assertTrue(contexto.contains("Estimativas de colheita"));
        assertTrue(contexto.contains("500 m? programados"));
        assertTrue(contexto.contains("Irrigar pela manh? cedo"));
        assertTrue(contexto.contains("SEM TELEMETRIA RECENTE"));
        assertTrue(contexto.contains("DADOS PENDENTES DE CADASTRO"));
        assertTrue(contexto.contains("coordenadas da fazenda"));
    }
}

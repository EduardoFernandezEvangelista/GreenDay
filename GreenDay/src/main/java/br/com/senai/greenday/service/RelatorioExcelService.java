package br.com.senai.greenday.service;

import br.com.senai.greenday.dto.IaSugestaoDTO;
import br.com.senai.greenday.model.Alerta;
import br.com.senai.greenday.model.Cultura;
import br.com.senai.greenday.model.Irrigacao;
import br.com.senai.greenday.model.Propriedade;
import lombok.RequiredArgsConstructor;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Gera o relat�rio em Excel com dados operacionais, sugest�es da IA e c�lculo de gastos. */
@Service
@RequiredArgsConstructor
public class RelatorioExcelService {

    private static final DateTimeFormatter DATA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final PropriedadeService propriedadeService;
    private final CulturaService culturaService;
    private final IrrigacaoService irrigacaoService;
    private final AlertaService alertaService;
    private final IaSugestaoService iaSugestaoService;

    @Value("${greenday.custo.agua-m3:5.00}")
    private double custoAguaM3;

    @Value("${greenday.custo.energia-kwh:0.85}")
    private double custoEnergiaKwh;

    @Value("${greenday.bomba.potencia-kw:1.5}")
    private double potenciaBombaKw;

    @Value("${greenday.irrigacao.vazao-litros-minuto:50}")
    private double vazaoLitrosMinuto;

    @Transactional(readOnly = true)
    public byte[] gerar(Long propriedadeId, String periodoInformado) {
        Periodo periodo = Periodo.from(periodoInformado);
        Propriedade propriedade = propriedadeService.buscarPorId(propriedadeId);
        LocalDateTime agora = LocalDateTime.now();
        LocalDateTime inicio = inicioPeriodo(periodo, agora);
        DateTimeFormatter formatador = periodo == Periodo.DIARIO ? DATA_HORA : DATA;

        List<Cultura> culturas = culturaService.listarPorPropriedade(propriedadeId);
        List<Alerta> alertas = alertaService.listarPorPropriedade(propriedadeId).stream()
                .filter(alerta -> alerta.getCriadoEm() != null && !alerta.getCriadoEm().isBefore(inicio))
                .sorted(Comparator.comparing(Alerta::getCriadoEm).reversed())
                .toList();
        List<Irrigacao> irrigacoes = irrigacaoService.listarPorPropriedade(propriedadeId).stream()
                .filter(irrigacao -> {
                    LocalDateTime data = dataReferencia(irrigacao);
                    return data != null && !data.isBefore(inicio) && !data.isAfter(agora);
                })
                .sorted(Comparator.comparing(this::dataReferencia).reversed())
                .toList();

        Map<Irrigacao, Double> volumes = new LinkedHashMap<>();
        double litrosTotais = 0d;
        for (Irrigacao irrigacao : irrigacoes) {
            double litros = volumeLitros(irrigacao);
            volumes.put(irrigacao, litros);
            litrosTotais += litros;
        }

        double vazao = vazaoLitrosMinuto > 0 ? vazaoLitrosMinuto : 50d;
        double metrosCubicos = litrosTotais / 1000d;
        double horasBomba = litrosTotais / vazao / 60d;
        double custoAgua = metrosCubicos * custoAguaM3;
        double custoEnergia = horasBomba * potenciaBombaKw * custoEnergiaKwh;
        double custoTotal = custoAgua + custoEnergia;

        List<IaSugestaoDTO> sugestoes;
        try {
            sugestoes = iaSugestaoService.gerarSemRegistrarAlertas(propriedade);
        } catch (Exception erro) {
            sugestoes = List.of();
        }

        try (Workbook workbook = new XSSFWorkbook(); ByteArrayOutputStream saida = new ByteArrayOutputStream()) {
            CellStyle negrito = estiloNegrito(workbook);
            CellStyle moeda = estiloMoeda(workbook);

            Sheet resumo = workbook.createSheet("Resumo");
            escreverLinha(resumo, 0, negrito, "GreenDay - Relat�rio " + periodo.getRotulo());
            escreverLinha(resumo, 1, null, "Fazenda", propriedade.getNome());
            escreverLinha(resumo, 2, null, "Localiza��o",
                    concatenar(propriedade.getCidade(), propriedade.getUf()));
            escreverLinha(resumo, 3, null, "�rea (ha)", propriedade.getAreaHectares());
            escreverLinha(resumo, 4, null, "Período", inicio.format(formatador) + " a " + agora.format(formatador));
            escreverLinha(resumo, 5, null, "Gerado em", agora.format(DATA_HORA));
            escreverLinha(resumo, 7, negrito, "INDICADORES DO PERÍODO");
            escreverLinha(resumo, 8, null, "Culturas cadastradas", culturas.size());
            escreverLinha(resumo, 9, null, "Irriga��es no per�odo", irrigacoes.size());
            escreverLinha(resumo, 10, null, "Volume total (L)", arredondar(litrosTotais));
            escreverLinha(resumo, 11, null, "Alertas no per�odo", alertas.size());
            escreverLinhaMoeda(resumo, 12, null, moeda, new int[]{1}, "Custo total (R$)", arredondar(custoTotal));
            escreverLinha(resumo, 13, null, "Sugest�es da IA", sugestoes.size());
            ajustarColunas(resumo, 2);

            Sheet sheetIrrigacoes = workbook.createSheet("Irriga��es");
            cabecalho(sheetIrrigacoes, negrito, "Data de refer�ncia", "Cultura", "Lâmina (mm)",
                    "Volume estimado (L)", "Volume aplicado (L)", "Status", "In�cio", "Fim",
                    "Dura��o (min)", "Custo �gua (R$)", "Custo energia (R$)", "Custo total (R$)");
            int linha = 1;
            for (Irrigacao irrigacao : irrigacoes) {
                double litros = volumes.get(irrigacao);
                double custoIrrigacaoAgua = litros / 1000d * custoAguaM3;
                double custoIrrigacaoEnergia = litros / vazao / 60d * potenciaBombaKw * custoEnergiaKwh;
                escreverLinhaMoeda(sheetIrrigacoes, linha++, null, moeda, new int[]{9, 10, 11},
                        dataReferencia(irrigacao).format(formatador),
                        nomeCultura(irrigacao),
                        irrigacao.getLaminaMilimetros(),
                        arredondar(irrigacao.getVolumeEstimadoLitros() == null ? 0d : irrigacao.getVolumeEstimadoLitros()),
                        arredondar(litros),
                        irrigacao.getStatus() == null ? "" : irrigacao.getStatus().name(),
                        formatarDataHora(irrigacao.getInicio()),
                        formatarDataHora(irrigacao.getFim()),
                        arredondar(duracaoMinutos(irrigacao)),
                        arredondar(custoIrrigacaoAgua),
                        arredondar(custoIrrigacaoEnergia),
                        arredondar(custoIrrigacaoAgua + custoIrrigacaoEnergia));
            }
            ajustarColunas(sheetIrrigacoes, 13);

            Sheet sheetCulturas = workbook.createSheet("Culturas");
            cabecalho(sheetCulturas, negrito, "Cultura", "Variedade", "�rea (ha)",
                    "Plantio", "Colheita estimada", "Lâmina (mm)", "Volume estimado (L)", "Status");
            linha = 1;
            for (Cultura cultura : culturas) {
                escreverLinha(sheetCulturas, linha++, null,
                        cultura.getNome(),
                        cultura.getVariedade(),
                        cultura.getAreaOcupadaHectares(),
                        formatarData(cultura.getDataPlantio()),
                        formatarData(cultura.getPrevisaoColheita()),
                        "-",
                        "-",
                        "-");
            }
            ajustarColunas(sheetCulturas, 9);

            Sheet sheetAlertas = workbook.createSheet("Alertas");
            cabecalho(sheetAlertas, negrito, "Data", "Tipo", "Severidade", "Mensagem", "Lido");
            linha = 1;
            for (Alerta alerta : alertas) {
                escreverLinha(sheetAlertas, linha++, null,
                        alerta.getCriadoEm() == null ? "" : alerta.getCriadoEm().format(DATA_HORA),
                        alerta.getTipo() == null ? "" : alerta.getTipo().name(),
                        alerta.getSeveridade() == null ? "" : alerta.getSeveridade().name(),
                        alerta.getMensagem(),
                        alerta.isLido() ? "SIM" : "N?fO");
            }
            ajustarColunas(sheetAlertas, 5);

            Sheet sheetGastos = workbook.createSheet("Gastos");
            escreverLinha(sheetGastos, 0, negrito, "CÁLCULO DE GASTOS - " + periodo.getRotulo().toUpperCase(Locale.ROOT));
            escreverLinha(sheetGastos, 1, negrito, "Item", "Quantidade", "Tarifa unit�ria", "Valor (R$)");
            escreverLinhaMoeda(sheetGastos, 2, null, moeda, new int[]{3}, "�gua aplicada",
                    arredondar(metrosCubicos) + " m�", "R$ " + fmt(custoAguaM3) + "/m�", arredondar(custoAgua));
            escreverLinhaMoeda(sheetGastos, 3, null, moeda, new int[]{3}, "Energia da bomba",
                    arredondar(horasBomba) + " h",
                    fmt(potenciaBombaKw) + " kW x R$ " + fmt(custoEnergiaKwh) + "/kWh", arredondar(custoEnergia));
            escreverLinhaMoeda(sheetGastos, 4, negrito, moeda, new int[]{3}, "TOTAL", "", "", arredondar(custoTotal));
            escreverLinha(sheetGastos, 6, null, "Vazão considerada", fmt(vazao) + " L/min");
            escreverLinha(sheetGastos, 7, null, "1 mm sobre 1 ha", "10.000 litros");
            escreverLinha(sheetGastos, 8, null, "Observa��o",
                    "Valores estimados com base nas tarifas configuradas no GreenDay. "
                            + "Confirme as tarifas locais com a concession�ria.");
            ajustarColunas(sheetGastos, 4);

            Sheet sheetSugestoes = workbook.createSheet("Sugest�es IA");
            cabecalho(sheetSugestoes, negrito, "Categoria", "Título", "Descri��o");
            linha = 1;
            for (IaSugestaoDTO sugestao : sugestoes) {
                escreverLinha(sheetSugestoes, linha++, null,
                        sugestao.getCategoria(), sugestao.getTitulo(), sugestao.getDescricao());
            }
            ajustarColunas(sheetSugestoes, 3);

            workbook.write(saida);
            return saida.toByteArray();
        } catch (IOException erro) {
            throw new IllegalStateException("N�o foi poss�vel gerar o arquivo Excel do relat�rio.", erro);
        }
    }

    private LocalDateTime inicioPeriodo(Periodo periodo, LocalDateTime agora) {
        return switch (periodo) {
            case DIARIO -> agora.toLocalDate().atStartOfDay();
            case SEMANAL -> agora.minusDays(7);
            case MENSAL -> agora.toLocalDate().withDayOfMonth(1).atStartOfDay();
        };
    }

    private LocalDateTime dataReferencia(Irrigacao irrigacao) {
        if (irrigacao.getInicio() != null) return irrigacao.getInicio();
        if (irrigacao.getFim() != null) return irrigacao.getFim();
        return irrigacao.getProgramadaPara();
    }

    private double volumeLitros(Irrigacao irrigacao) {
        if (irrigacao.getVolumeLitros() != null && irrigacao.getVolumeLitros() > 0) {
            return irrigacao.getVolumeLitros();
        }
        return irrigacao.getVolumeEstimadoLitros() == null ? 0d : irrigacao.getVolumeEstimadoLitros();
    }

    private double duracaoMinutos(Irrigacao irrigacao) {
        if (irrigacao.getInicio() == null || irrigacao.getFim() == null) return 0d;
        return java.time.Duration.between(irrigacao.getInicio(), irrigacao.getFim()).toMinutes();
    }

    private String nomeCultura(Irrigacao irrigacao) {
        return irrigacao.getCultura() == null ? "N�o informada" : irrigacao.getCultura().getNome();
    }

    private String concatenar(String cidade, String uf) {
        if (cidade == null && uf == null) return "N�o informada";
        if (cidade == null) return uf;
        if (uf == null) return cidade;
        return cidade + "/" + uf;
    }

    private String formatarDataHora(LocalDateTime valor) {
        return valor == null ? "" : valor.format(DATA_HORA);
    }

    private String formatarData(java.time.LocalDate valor) {
        return valor == null ? "" : valor.format(DATA);
    }

    private double arredondar(Double valor) {
        return valor == null ? 0d : Math.round(valor * 100d) / 100d;
    }

    private String fmt(double valor) {
        return String.format(Locale.ROOT, "%.2f", valor);
    }

    private CellStyle estiloNegrito(Workbook workbook) {
        CellStyle estilo = workbook.createCellStyle();
        Font fonte = workbook.createFont();
        fonte.setBold(true);
        estilo.setFont(fonte);
        return estilo;
    }

    private CellStyle estiloMoeda(Workbook workbook) {
        CellStyle estilo = workbook.createCellStyle();
        estilo.setDataFormat(workbook.createDataFormat().getFormat("R$ #,##0.00"));
        return estilo;
    }

    private void cabecalho(Sheet sheet, CellStyle estilo, String... colunas) {
        Row linha = sheet.createRow(0);
        for (int i = 0; i < colunas.length; i++) {
            Cell celula = linha.createCell(i);
            celula.setCellValue(colunas[i]);
            celula.setCellStyle(estilo);
        }
    }

    private void escreverLinha(Sheet sheet, int indice, CellStyle estilo, Object... valores) {
        escreverLinhaComEstilos(sheet, indice, estilo, null, null, valores);
    }

    private void escreverLinhaMoeda(Sheet sheet, int indice, CellStyle estilo, CellStyle moeda,
                                    int[] colunasMoeda, Object... valores) {
        escreverLinhaComEstilos(sheet, indice, estilo, moeda, colunasMoeda, valores);
    }

    private void escreverLinhaComEstilos(Sheet sheet, int indice, CellStyle estilo, CellStyle moeda,
                                         int[] colunasMoeda, Object... valores) {
        Row linha = sheet.createRow(indice);
        int coluna = 0;
        for (Object valor : valores) {
            Cell celula = linha.createCell(coluna);
            if (valor instanceof Number numero) {
                celula.setCellValue(numero.doubleValue());
            } else if (valor != null) {
                celula.setCellValue(String.valueOf(valor));
            }
            if (estilo != null) celula.setCellStyle(estilo);
            if (colunasMoeda != null) {
                for (int colunaMoeda : colunasMoeda) {
                    if (colunaMoeda == coluna && valor instanceof Number && moeda != null) {
                        celula.setCellStyle(moeda);
                    }
                }
            }
            coluna++;
        }
    }

    private void ajustarColunas(Sheet sheet, int quantidade) {
        for (int i = 0; i < quantidade; i++) {
            try {
                sheet.autoSizeColumn(i);
            } catch (Exception ignorado) {
                sheet.setColumnWidth(i, 4000);
            }
        }
    }

    public enum Periodo {
        DIARIO("Di�rio"),
        SEMANAL("Semanal"),
        MENSAL("Mensal");

        private final String rotulo;

        Periodo(String rotulo) {
            this.rotulo = rotulo;
        }

        public String getRotulo() {
            return rotulo;
        }

        public static Periodo from(String valor) {
            if (valor == null) return SEMANAL;
            try {
                return valueOf(valor.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException erro) {
                return SEMANAL;
            }
        }
    }
}

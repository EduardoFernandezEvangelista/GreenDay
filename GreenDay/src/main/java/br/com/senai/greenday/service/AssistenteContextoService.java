package br.com.senai.greenday.service;

import br.com.senai.greenday.model.Alerta;
import br.com.senai.greenday.model.CatalogoCultura;
import br.com.senai.greenday.model.Clima;
import br.com.senai.greenday.model.Cultura;
import br.com.senai.greenday.model.DadosSensor;
import br.com.senai.greenday.model.Irrigacao;
import br.com.senai.greenday.model.Praga;
import br.com.senai.greenday.model.Propriedade;
import br.com.senai.greenday.model.RegiaoAgricola;
import br.com.senai.greenday.model.Sensor;
import br.com.senai.greenday.model.ZoneamentoAgricola;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class AssistenteContextoService {

    private static final int MAX_CONTEXTO = 9000;
    private static final DateTimeFormatter DATA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final CulturaService culturaService;
    private final SensorService sensorService;
    private final ClimaService climaService;
    private final IrrigacaoService irrigacaoService;
    private final AlertaService alertaService;
    private final Esp32MonitoramentoService esp32MonitoramentoService;
    private final CatalogoCulturaService catalogoCulturaService;
    private final PragaService pragaService;
    private final RegiaoAgricolaService regiaoAgricolaService;
    private final ZoneamentoAgricolaService zoneamentoAgricolaService;

    @Transactional(readOnly = true)
    public String montarContexto(Propriedade propriedade) {
        if (propriedade == null || propriedade.getId() == null) {
            return "";
        }

        Long id = propriedade.getId();
        StringBuilder contexto = new StringBuilder();
        contexto.append("DADOS DA FAZENDA DO PRODUTOR (origem: banco de dados do GreenDay):\n");
        adicionarFazenda(contexto, propriedade);
        List<Cultura> culturas = adicionarCulturas(contexto, id, propriedade);
        List<Irrigacao> irrigacoes = irrigacaoService.listarPorPropriedade(id);
        Clima clima = adicionarClima(contexto, id);
        adicionarPlanejamentoAgua(contexto, culturas, irrigacoes);
        adicionarHorariosIrrigacao(contexto, clima, id);
        adicionarEstimativaColheita(contexto, culturas);
        adicionarRegiao(contexto, propriedade);
        adicionarZoneamento(contexto, propriedade, culturas);
        adicionarSensores(contexto, id);
        adicionarIrrigacoes(contexto, irrigacoes);
        adicionarAlertas(contexto, id);
        adicionarDispositivos(contexto, id);
        adicionarPragas(contexto, culturas);
        adicionarPendencias(contexto, propriedade, culturas, irrigacoes, clima);
        contexto.append("\nUse esses dados quando forem relevantes � resposta. N�o pe�a ao produtor informa��es que j� estejam aqui. ")
                .append("Nos DADOS PENDENTES, fa�a uma pergunta objetiva ao produtor, uma por vez, antes de calcular; ")
                .append("se ele n�o responder, diga que n�o h� informa��o cadastrada e oriente onde cadastr�-la. ")
                .append("Nunca invente valores e mencione a data/hora das medi��es quando cit�-las.");

        return limitar(contexto.toString(), MAX_CONTEXTO);
    }

    private void adicionarFazenda(StringBuilder contexto, Propriedade propriedade) {
        StringBuilder linha = new StringBuilder("- Fazenda: ").append(nvl(propriedade.getNome()));
        String cidade = nvl(propriedade.getCidade());
        String uf = nvl(propriedade.getUf());
        linha.append("; localiza��o: ").append(cidade).append("/").append(uf);
        if (propriedade.getRegiao() != null && !propriedade.getRegiao().isBlank()) {
            linha.append(" (regi�o: ").append(propriedade.getRegiao().trim()).append(")");
        }
        if (propriedade.getAreaHectares() != null) {
            linha.append("; �rea: ").append(numero(propriedade.getAreaHectares())).append(" ha");
        }
        if (propriedade.getLatitude() != null && propriedade.getLongitude() != null) {
            linha.append("; coordenadas: ")
                    .append(numero(propriedade.getLatitude())).append(", ")
                    .append(numero(propriedade.getLongitude()));
        }
        if (propriedade.getAltitude() != null) {
            linha.append("; altitude: ").append(numero(propriedade.getAltitude())).append(" m");
        }
        contexto.append(linha).append("\n");
    }

    private List<Cultura> adicionarCulturas(StringBuilder contexto, Long id, Propriedade propriedade) {
        List<Cultura> culturas = culturaService.listarPorPropriedade(id);
        if (!culturas.isEmpty()) {
            contexto.append("- Culturas plantadas:\n");
            for (Cultura cultura : culturas.stream().limit(8).toList()) {
                StringBuilder linha = new StringBuilder("  ??? ").append(nvl(cultura.getNome()));
                if (cultura.getCatalogoCultura() != null && cultura.getCatalogoCultura().getNome() != null) {
                    linha.append(" (").append(cultura.getCatalogoCultura().getNome()).append(")");
                }
                if (cultura.getVariedade() != null && !cultura.getVariedade().isBlank()) {
                    linha.append(", variedade ").append(cultura.getVariedade().trim());
                }
                if (cultura.getDataPlantio() != null) {
                    linha.append("; plantio ").append(DATA.format(cultura.getDataPlantio()));
                }
                if (cultura.getPrevisaoColheita() != null) {
                    linha.append("; colheita prevista ").append(DATA.format(cultura.getPrevisaoColheita()));
                }
                if (cultura.getAreaOcupadaHectares() != null) {
                    linha.append("; �rea ").append(numero(cultura.getAreaOcupadaHectares())).append(" ha");
                }
                contexto.append(linha).append("\n");
            }
        }

        String uf = propriedade.getUf();
        if (uf == null || uf.isBlank()) {
            return culturas;
        }
        List<String> recomendadas = catalogoCulturaService.listarPorUf(uf).stream()
                .limit(8)
                .map(CatalogoCultura::getNome)
                .filter(nome -> nome != null && !nome.isBlank())
                .toList();
        if (!recomendadas.isEmpty()) {
            contexto.append("- Culturas recomendadas para ").append(uf.toUpperCase())
                    .append(" (cat�logo GreenDay): ").append(String.join(", ", recomendadas)).append("\n");
        }
        return culturas;
    }

    private void adicionarRegiao(StringBuilder contexto, Propriedade propriedade) {
        Optional<RegiaoAgricola> busca = regiaoAgricolaService.buscarPorUf(propriedade.getUf());
        if (busca.isEmpty()) {
            return;
        }
        RegiaoAgricola regiao = busca.get();
        StringBuilder linha = new StringBuilder("- Regi�o agr�cola (").append(nvl(regiao.getUf())).append("): ")
                .append(nvl(regiao.getRegiao()));
        if (regiao.getClimaPredominante() != null && !regiao.getClimaPredominante().isBlank()) {
            linha.append("; clima: ").append(regiao.getClimaPredominante());
        }
        if (regiao.getTemperaturaMediaC() != null) {
            linha.append("; temperatura mídia: ").append(numero(regiao.getTemperaturaMediaC())).append(" �C");
        }
        if (regiao.getPrecipitacaoAnualMm() != null) {
            linha.append("; chuva anual: ").append(numero(regiao.getPrecipitacaoAnualMm())).append(" mm");
        }
        if (regiao.getTiposSolo() != null && !regiao.getTiposSolo().isBlank()) {
            linha.append("; solos: ").append(regiao.getTiposSolo());
        }
        if (regiao.getCulturasDestacadas() != null && !regiao.getCulturasDestacadas().isBlank()) {
            linha.append("; culturas em destaque: ").append(regiao.getCulturasDestacadas());
        }
        contexto.append(linha).append("\n");
    }

    private void adicionarZoneamento(StringBuilder contexto, Propriedade propriedade, List<Cultura> culturas) {
        String uf = propriedade.getUf();
        if (uf == null || uf.isBlank()) {
            return;
        }
        List<String> codigos = codigosCulturas(culturas);
        if (codigos.isEmpty()) {
            return;
        }
        contexto.append("- Janelas de plantio no banco (").append(uf.toUpperCase()).append("):\n");
        for (String codigo : codigos.stream().limit(4).toList()) {
            Optional<ZoneamentoAgricola> busca = zoneamentoAgricolaService.buscar(uf, codigo);
            if (busca.isEmpty()) {
                continue;
            }
            ZoneamentoAgricola zoneamento = busca.get();
            contexto.append("  ??? ").append(nvl(zoneamento.getCulturaNome()))
                    .append(": plantio de ").append(zoneamento.getJanelaPlantio());
            if (zoneamento.getCicloMedioDias() != null) {
                contexto.append("; ciclo m�dio ").append(zoneamento.getCicloMedioDias()).append(" dias");
            }
            if (zoneamento.getObservacoes() != null && !zoneamento.getObservacoes().isBlank()) {
                contexto.append("; ").append(limitar(zoneamento.getObservacoes(), 220));
            }
            contexto.append("\n");
        }
    }

    private void adicionarPragas(StringBuilder contexto, List<Cultura> culturas) {
        List<String> codigos = codigosCulturas(culturas);
        if (codigos.isEmpty()) {
            return;
        }
        List<Praga> pragas = pragaService.listarPorCulturas(codigos);
        if (pragas.isEmpty()) {
            return;
        }
        contexto.append("- Pragas e doen�as frequentes nas culturas da fazenda (cat�logo GreenDay):\n");
        for (Praga praga : pragas.stream().limit(5).toList()) {
            contexto.append("  ??? ").append(nvl(praga.getNome()));
            if (praga.getCategoria() != null) {
                contexto.append(" (").append(praga.getCategoria()).append(")");
            }
            if (praga.getSintomas() != null && !praga.getSintomas().isBlank()) {
                contexto.append(": ").append(limitar(praga.getSintomas(), 200));
            }
            if (praga.getManejoIntegrado() != null && !praga.getManejoIntegrado().isBlank()) {
                contexto.append(" Manejo: ").append(limitar(praga.getManejoIntegrado(), 180));
            }
            contexto.append("\n");
        }
    }

    private static List<String> codigosCulturas(List<Cultura> culturas) {
        Set<String> codigos = new LinkedHashSet<>();
        for (Cultura cultura : culturas) {
            if (cultura.getCatalogoCultura() != null && cultura.getCatalogoCultura().getCodigo() != null) {
                codigos.add(cultura.getCatalogoCultura().getCodigo().trim().toUpperCase());
            }
        }
        return List.copyOf(codigos);
    }

    private Clima adicionarClima(StringBuilder contexto, Long id) {
        Clima clima = climaService.ultimoOuNull(id);
        if (clima == null) {
            return null;
        }
        StringBuilder linha = new StringBuilder("- Clima mais recente: ");
        if (clima.getTemperaturaCelsius() != null) {
            linha.append("temperatura ").append(numero(clima.getTemperaturaCelsius())).append(" �C");
        }
        if (clima.getUmidadeRelativa() != null) {
            linha.append("; umidade do ar ").append(numero(clima.getUmidadeRelativa())).append("%");
        }
        if (clima.getPrecipitacaoMm() != null) {
            linha.append("; precipita��o ").append(numero(clima.getPrecipitacaoMm())).append(" mm");
        }
        if (clima.getVelocidadeVentoKmh() != null) {
            linha.append("; vento ").append(numero(clima.getVelocidadeVentoKmh())).append(" km/h");
        }
        if (clima.getDescricao() != null && !clima.getDescricao().isBlank()) {
            linha.append("; ").append(clima.getDescricao().trim());
        }
        if (clima.getColetadoEm() != null) {
            linha.append("; coletado em ").append(DATA_HORA.format(clima.getColetadoEm()));
        }
        contexto.append(linha).append("\n");
        return clima;
    }

    private void adicionarPlanejamentoAgua(StringBuilder contexto, List<Cultura> culturas, List<Irrigacao> irrigacoes) {
        StringBuilder bloco = new StringBuilder("- Planejamento de �gua (valores calculados pelo sistema):\n");
        boolean alguma = false;
        for (Cultura cultura : culturas.stream().limit(8).toList()) {
            CatalogoCultura catalogo = cultura.getCatalogoCultura();
            Double area = cultura.getAreaOcupadaHectares();
            if (catalogo == null || area == null || area <= 0) continue;
            Double minimo = catalogo.getAguaCicloMinMm();
            Double maximo = catalogo.getAguaCicloMaxMm();
            if (minimo == null && maximo == null) continue;
            double litrosMin = irrigacaoService.calcularVolumeLitros(area, minimo != null ? minimo : maximo);
            double litrosMax = irrigacaoService.calcularVolumeLitros(area, maximo != null ? maximo : minimo);
            alguma = true;
            StringBuilder linha = new StringBuilder("  ??? ").append(nvl(cultura.getNome()))
                    .append(" (").append(numero(area)).append(" ha): ");
            if (minimo != null && maximo != null && !minimo.equals(maximo)) {
                linha.append("necessidade ").append(numero(minimo)).append(" a ").append(numero(maximo)).append(" mm");
            } else {
                linha.append("necessidade ").append(numero(minimo != null ? minimo : maximo)).append(" mm");
            }
            if (catalogo.getUnidadeAguaReferencia() != null && !catalogo.getUnidadeAguaReferencia().isBlank()) {
                linha.append(" (").append(catalogo.getUnidadeAguaReferencia()).append(")");
            }
            linha.append(", cerca de ").append(numero(litrosMin / 1000d)).append(" a ")
                    .append(numero(litrosMax / 1000d)).append(" m� por ciclo");
            if (catalogo.getFaseCritica() != null && !catalogo.getFaseCritica().isBlank()) {
                linha.append("; fase cr�tica: ").append(limitar(catalogo.getFaseCritica(), 90));
            }
            if (catalogo.getManejoIrrigacao() != null && !catalogo.getManejoIrrigacao().isBlank()) {
                linha.append("; manejo: ").append(limitar(catalogo.getManejoIrrigacao(), 160));
            }
            bloco.append(linha).append("\n");
        }
        double programado = irrigacoes.stream()
                .filter(i -> i.getStatus() == Irrigacao.Status.AGENDADA || i.getStatus() == Irrigacao.Status.EM_ANDAMENTO)
                .mapToDouble(i -> i.getVolumeEstimadoLitros() != null ? i.getVolumeEstimadoLitros() : 0d)
                .sum();
        double aplicado = irrigacoes.stream()
                .filter(i -> i.getStatus() == Irrigacao.Status.CONCLUIDA)
                .mapToDouble(i -> i.getVolumeLitros() != null ? i.getVolumeLitros() : 0d)
                .sum();
        if (programado > 0 || aplicado > 0) {
            alguma = true;
            bloco.append("  ??? Volume registrado: ").append(numero(aplicado / 1000d)).append(" m� aplicados e ")
                    .append(numero(programado / 1000d)).append(" m� programados (1 mm/ha = 10.000 L).\n");
        }
        if (alguma) contexto.append(bloco);
    }

    private void adicionarHorariosIrrigacao(StringBuilder contexto, Clima clima, Long id) {
        Double umidadeSolo = sensorService.ultimaUmidadeSolo(id).orElse(null);
        contexto.append("- Refer�ncia de hor�rio de irriga��o: ")
                .append(irrigacaoService.recomendarHorario(clima, umidadeSolo));
        if (clima != null) {
            if (clima.getTemperaturaCelsius() != null) {
                contexto.append(" Temperatura: ").append(numero(clima.getTemperaturaCelsius())).append(" �C;");
            }
            if (clima.getVelocidadeVentoKmh() != null) {
                contexto.append(" vento: ").append(numero(clima.getVelocidadeVentoKmh())).append(" km/h;");
            }
            if (clima.getPrecipitacaoMm() != null) {
                contexto.append(" precipita��o: ").append(numero(clima.getPrecipitacaoMm())).append(" mm;");
            }
        }
        if (umidadeSolo != null) {
            contexto.append(" umidade do solo: ").append(numero(umidadeSolo)).append("%.");
        }
        contexto.append("\n");
    }

    private void adicionarEstimativaColheita(StringBuilder contexto, List<Cultura> culturas) {
        LocalDate hoje = LocalDate.now();
        StringBuilder bloco = new StringBuilder("- Estimativas de colheita calculadas:\n");
        boolean alguma = false;
        for (Cultura cultura : culturas.stream().limit(8).toList()) {
            LocalDate prevista = cultura.getPrevisaoColheita();
            LocalDate plantio = cultura.getDataPlantio();
            Integer ciclo = cultura.getCatalogoCultura() == null ? null
                    : cultura.getCatalogoCultura().getCicloMedioDias();
            if (prevista == null && plantio != null && ciclo != null) {
                prevista = plantio.plusDays(ciclo);
            }
            if (prevista == null) continue;
            alguma = true;
            long dias = ChronoUnit.DAYS.between(hoje, prevista);
            bloco.append("  ??? ").append(nvl(cultura.getNome())).append(": ").append(DATA.format(prevista));
            if (dias > 0) {
                bloco.append(" (").append(dias).append(" dias)");
            } else if (dias == 0) {
                bloco.append(" (hoje)");
            } else {
                bloco.append(" (").append(Math.abs(dias)).append(" dias atr�s)");
            }
            if (cultura.getPrevisaoColheita() == null) {
                bloco.append(" [calculada pelo ciclo do cat�logo]");
            }
            bloco.append("\n");
        }
        if (alguma) contexto.append(bloco);
    }

    private void adicionarSensores(StringBuilder contexto, Long id) {
        StringBuilder linha = new StringBuilder("- Leituras dos sensores:");
        boolean alguma = false;
        for (Sensor.Tipo tipo : Sensor.Tipo.values()) {
            var leitura = sensorService.ultimaLeitura(id, tipo);
            if (leitura.isEmpty()) {
                continue;
            }
            DadosSensor dados = leitura.get();
            alguma = true;
            linha.append("\n  ??? ").append(tipo.getDescricao()).append(": ")
                    .append(numero(dados.getValor())).append(" ").append(tipo.getUnidadeMedida());
            if (dados.getMedidoEm() != null) {
                linha.append(" (").append(DATA_HORA.format(dados.getMedidoEm())).append(")");
            }
        }
        if (alguma) {
            contexto.append(linha).append("\n");
        }
    }

    private void adicionarIrrigacoes(StringBuilder contexto, List<Irrigacao> irrigacoes) {
        List<Irrigacao> proximas = irrigacoes.stream()
                .filter(i -> i.getStatus() == Irrigacao.Status.AGENDADA
                        || i.getStatus() == Irrigacao.Status.EM_ANDAMENTO)
                .sorted(Comparator.comparing(Irrigacao::getProgramadaPara,
                        Comparator.nullsLast(Comparator.naturalOrder())))
                .limit(4)
                .toList();
        if (proximas.isEmpty()) {
            return;
        }
        contexto.append("- Irriga��es programadas:\n");
        for (Irrigacao irrigacao : proximas) {
            StringBuilder linha = new StringBuilder("  ??? ");
            if (irrigacao.getProgramadaPara() != null) {
                linha.append(DATA_HORA.format(irrigacao.getProgramadaPara())).append(": ");
            }
            if (irrigacao.getLaminaMilimetros() != null) {
                linha.append("l�mina ").append(numero(irrigacao.getLaminaMilimetros())).append(" mm");
            }
            if (irrigacao.getCultura() != null && irrigacao.getCultura().getNome() != null) {
                linha.append("; cultura ").append(irrigacao.getCultura().getNome());
            }
            if (irrigacao.getVolumeEstimadoLitros() != null) {
                linha.append("; volume estimado ").append(numero(irrigacao.getVolumeEstimadoLitros() / 1000d)).append(" m�");
            }
            linha.append("; status ").append(irrigacao.getStatus());
            contexto.append(linha).append("\n");
        }
    }

    private void adicionarAlertas(StringBuilder contexto, Long id) {
        List<Alerta> alertas = alertaService.listarNaoLidos(id);
        if (alertas.isEmpty()) {
            return;
        }
        contexto.append("- Alertas n�o lidos:\n");
        for (Alerta alerta : alertas.stream().limit(5).toList()) {
            contexto.append("  ??? ").append(alerta.getSeveridade()).append(" - ")
                    .append(alerta.getTipo()).append(": ").append(nvl(alerta.getMensagem()));
            if (alerta.getCriadoEm() != null) {
                contexto.append(" (").append(DATA_HORA.format(alerta.getCriadoEm())).append(")");
            }
            contexto.append("\n");
        }
    }

    private void adicionarDispositivos(StringBuilder contexto, Long id) {
        List<Map<String, Object>> dispositivos = esp32MonitoramentoService.ultimas(id);
        if (dispositivos.isEmpty()) {
            return;
        }
        contexto.append("- Dispositivos IoT:\n");
        for (Map<String, Object> dispositivo : dispositivos.stream().limit(5).toList()) {
            StringBuilder linha = new StringBuilder("  ??? ")
                    .append(nvl(dispositivo.get("apelido")))
                    .append(" (").append(nvl(dispositivo.get("codigoDispositivo"))).append("): ")
                    .append(Boolean.TRUE.equals(dispositivo.get("online")) ? "online" : "offline");
            if (dispositivo.get("bombaLigada") != null) {
                linha.append("; bomba ")
                        .append(Boolean.TRUE.equals(dispositivo.get("bombaLigada")) ? "ligada" : "desligada");
            }
            if (dispositivo.get("umidadeSolo") != null) {
                linha.append("; umidade do solo ").append(numero(dispositivo.get("umidadeSolo"))).append("%");
            }
            if (dispositivo.get("temperatura") != null) {
                linha.append("; temperatura ").append(numero(dispositivo.get("temperatura"))).append(" �C");
            }
            Object modo = dispositivo.get("modoOperacao");
            if (modo != null && !String.valueOf(modo).isBlank()) {
                linha.append("; modo ").append(modo);
            }
            Object referencia = dispositivo.get("coletadoEm") != null
                    ? dispositivo.get("coletadoEm") : dispositivo.get("ultimoContato");
            if (referencia instanceof LocalDateTime data) {
                long minutos = Duration.between(data, LocalDateTime.now()).toMinutes();
                linha.append("; �ltimo contato ").append(DATA_HORA.format(data))
                        .append(" (").append(minutos).append(" min atr�s)");
                if (minutos > 15) linha.append(" - SEM TELEMETRIA RECENTE");
            }
            if (!Boolean.TRUE.equals(dispositivo.get("online")) && dispositivo.get("ultimoErroIoT") != null) {
                linha.append("; erro: ").append(dispositivo.get("ultimoErroIoT"));
            }
            contexto.append(linha).append("\n");
        }
    }

    private void adicionarPendencias(StringBuilder contexto, Propriedade propriedade, List<Cultura> culturas,
                                     List<Irrigacao> irrigacoes, Clima clima) {
        List<String> pendencias = new ArrayList<>();
        if (propriedade.getAreaHectares() == null) {
            pendencias.add("�rea da fazenda (/propriedades)");
        }
        if (propriedade.getUf() == null || propriedade.getUf().isBlank()) {
            pendencias.add("UF da fazenda (/propriedades)");
        }
        if (propriedade.getLatitude() == null || propriedade.getLongitude() == null) {
            pendencias.add("coordenadas da fazenda (/propriedades, permitem buscar o clima)");
        }
        if (culturas.isEmpty()) {
            pendencias.add("nenhuma cultura cadastrada (/culturas)");
        }
        for (Cultura cultura : culturas.stream().limit(3).toList()) {
            if (cultura.getDataPlantio() == null) {
                pendencias.add("data de plantio de " + nvl(cultura.getNome()) + " (/culturas)");
            }
            if (cultura.getAreaOcupadaHectares() == null) {
                pendencias.add("�rea de " + nvl(cultura.getNome()) + " (/culturas)");
            }
        }
        if (irrigacoes.isEmpty()) {
            pendencias.add("nenhuma irriga��o planejada (/irrigacao)");
        }
        if (clima == null) {
            pendencias.add("clima n�o coletado (/clima)");
        }
        if (sensorService.ultimaUmidadeSolo(propriedade.getId()).isEmpty()) {
            pendencias.add("leitura de umidade do solo (/sensores ou ESP32)");
        }
        if (pendencias.isEmpty()) return;
        contexto.append("- DADOS PENDENTES DE CADASTRO: ").append(String.join("; ", pendencias)).append("\n");
    }

    private static String nvl(Object valor) {
        if (valor == null || valor.toString().isBlank()) {
            return "n�o informado";
        }
        return valor.toString().trim();
    }

    private static String numero(Object valor) {
        if (valor instanceof Number numero) {
            double v = numero.doubleValue();
            return v == Math.rint(v) ? String.valueOf((long) v) : String.format(Locale.ROOT, "%.2f", v);
        }
        return nvl(valor);
    }

    private static String limitar(String texto, int maximo) {
        return texto.length() <= maximo ? texto : texto.substring(0, maximo);
    }
}

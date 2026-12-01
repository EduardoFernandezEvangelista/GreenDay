package br.com.senai.greenday.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import br.com.senai.greenday.dto.ConsultaEsp32DTO;
import br.com.senai.greenday.dto.Esp32LeituraDTO;
import br.com.senai.greenday.model.Esp32;
import br.com.senai.greenday.model.Esp32Leitura;
import br.com.senai.greenday.model.Sensor;
import br.com.senai.greenday.repository.DadosSensorRepository;
import br.com.senai.greenday.repository.Esp32LeituraRepository;
import br.com.senai.greenday.repository.Esp32Repository;
import br.com.senai.greenday.repository.SensorRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

/** Consulta os ESP32 pela rede local e alimenta o modelo Sensor/DadosSensor já utilizado pelo GreenDay. */
@Service
@RequiredArgsConstructor
@Slf4j
public class Esp32MonitoramentoService {
    private final Esp32Repository esp32Repository;
    private final Esp32LeituraRepository leituraRepository;
    private final SensorRepository sensorRepository;
    private final DadosSensorRepository dadosSensorRepository;
    private final Esp32Service esp32Service;
    private final SensorService sensorService;
    private final Esp32LeituraService leituraService;
    private final AlertaService alertaService;
    private final ObjectMapper objectMapper;
    private final AtomicBoolean executando = new AtomicBoolean(false);

    @Scheduled(fixedDelayString = "${greenday.iot.interval-ms:5000}", initialDelay = 2000)
    public void coletarDispositivos() {
        if (!executando.compareAndSet(false, true)) return;
        try {
            esp32Repository.findAllComPropriedade().stream()
                    .filter(d -> d.getEnderecoIp() != null && !d.getEnderecoIp().isBlank())
                    .forEach(d -> {
                        try { coletar(d); }
                        catch (Exception erro) {
                            log.warn("Falha ao consultar ESP32 {}: {}", d.getId(), erro.getMessage());
                        }
                    });
        } finally {
            executando.set(false);
        }
    }

    public Map<String, Object> coletarAgora(Long propriedadeId, Long dispositivoId) {
        Esp32 dispositivo = esp32Service.buscarDaPropriedadeComPropriedade(dispositivoId, propriedadeId);
        coletar(dispositivo);
        return resumo(dispositivo);
    }

    private void coletar(Esp32 dispositivo) {
        ConsultaEsp32DTO consulta = esp32Service.consultar(dispositivo.getEnderecoIp(), "dados");
        LocalDateTime instante = consulta.getConsultadoEm() != null ? consulta.getConsultadoEm() : LocalDateTime.now();
        JsonNode raiz = null;
        if (consulta.isOnline() && consulta.getDados() != null) {
            try {
                raiz = objectMapper.readTree(objectMapper.writeValueAsString(consulta.getDados()));
            } catch (Exception erro) {
                log.warn("Resposta JSON inválida do ESP32 {}", dispositivo.getId());
            }
        }

        if (consulta.isOnline() && raiz != null) {
            Double umidadeSolo = numero(raiz, "umidadeSolo", "umidade_solo", "soil", "soilMoisture", "soilPercent");
            // O firmware informa o diagnóstico; não gravamos zeros quando o sensor falha.
            if (!Boolean.FALSE.equals(booleano(raiz, "sensorSolo", "sensorSoloFuncionando"))) {
                registrarSensor(dispositivo, Sensor.Tipo.UMIDADE_SOLO, umidadeSolo, instante);
            }
            registrarSensor(dispositivo, Sensor.Tipo.UMIDADE_AR,
                    numero(raiz, "umidadeAr", "umidade_ar", "humidity", "humidityAir"), instante);
            registrarSensor(dispositivo, Sensor.Tipo.TEMPERATURA,
                    numero(raiz, "temperatura", "temperaturaCelsius", "temperature", "temp"), instante);
            if (umidadeSolo != null && umidadeSolo >= 0 && umidadeSolo <= 100) {
                alertaService.avaliarUmidadeSolo(dispositivo.getPropriedade().getId(), umidadeSolo);
            }
        }

        LocalDateTime ultimoContato = consulta.isOnline() ? instante : dispositivo.getUltimoContato();
        alertaService.avaliarConexaoIoT(dispositivo.getPropriedade().getId(), dispositivo.getApelido(),
                consulta.isOnline(), ultimoContato, consulta.getErro());

        leituraService.registrar(dispositivo.getId(), consulta.isOnline(),
                booleano(raiz, "bombaLigada", "ligada", "ligado", "irrigando", "pump", "statusBomba", "estadoBomba", "status"),
                texto(raiz, "modoOperacao", "modo", "mode"), consulta.getErro(), instante);
    }

    private void registrarSensor(Esp32 dispositivo, Sensor.Tipo tipo, Double valor, LocalDateTime instante) {
        if (valor == null || !Double.isFinite(valor)) return;
        boolean dentroDaFaixa = switch (tipo) {
            case UMIDADE_SOLO, UMIDADE_AR -> valor >= 0 && valor <= 100;
            case TEMPERATURA -> valor >= -40 && valor <= 85;
            default -> true;
        };
        if (dentroDaFaixa) {
            sensorService.registrarLeituraIoT(dispositivo.getId(), dispositivo.getPropriedade().getId(), tipo, valor, instante);
        } else {
            log.warn("Leitura fora da faixa ignorada: dispositivo={}, tipo={}, valor={}",
                    dispositivo.getId(), tipo, valor);
        }
    }

    public List<Map<String, Object>> ultimas(Long propriedadeId) {
        List<Map<String, Object>> resultado = new ArrayList<>();
        for (Esp32 dispositivo : esp32Repository.findByPropriedadeId(propriedadeId)) {
            resultado.add(resumo(dispositivo));
        }
        return resultado;
    }

    public List<Esp32LeituraDTO> historico(Long propriedadeId, Long dispositivoId) {
        List<Esp32> dispositivos = dispositivoId == null
                ? esp32Repository.findByPropriedadeId(propriedadeId)
                : List.of(esp32Service.buscarDaPropriedade(dispositivoId, propriedadeId));
        return dispositivos.stream()
                .flatMap(d -> leituraRepository.findTop500ByEsp32IdOrderByColetadoEmDesc(d.getId()).stream())
                .sorted(Comparator.comparing(Esp32Leitura::getColetadoEm).reversed())
                .limit(1000)
                .map(Esp32LeituraDTO::fromEntity)
                .toList();
    }

    private Map<String, Object> resumo(Esp32 dispositivo) {
        Map<String, Object> dados = new LinkedHashMap<>();
        dados.put("esp32Id", dispositivo.getId());
        dados.put("apelido", dispositivo.getApelido());
        dados.put("codigoDispositivo", dispositivo.getCodigoDispositivo());
        dados.put("enderecoIp", dispositivo.getEnderecoIp());
        dados.put("online", dispositivo.isOnline());
        dados.put("bombaLigada", dispositivo.getBombaLigada());
        dados.put("modoOperacao", dispositivo.getModoOperacao());
        dados.put("ultimoErroIoT", dispositivo.getUltimoErroIoT());
        dados.put("ultimoContato", dispositivo.getUltimoContato());

        for (Sensor sensor : sensorRepository.findByEsp32Id(dispositivo.getId())) {
            dadosSensorRepository.findFirstBySensorIdOrderByMedidoEmDesc(sensor.getId()).ifPresent(leitura -> {
                switch (sensor.getTipo()) {
                    case UMIDADE_SOLO -> dados.put("umidadeSolo", leitura.getValor());
                    case UMIDADE_AR -> dados.put("umidadeAr", leitura.getValor());
                    case TEMPERATURA -> dados.put("temperatura", leitura.getValor());
                    default -> { }
                }
            });
        }
        leituraRepository.findFirstByEsp32IdAndOnlineTrueOrderByColetadoEmDesc(dispositivo.getId())
                .ifPresent(leitura -> dados.put("coletadoEm", leitura.getColetadoEm()));
        return dados;
    }

    private JsonNode procurar(JsonNode node, Set<String> chaves) {
        if (node == null) return null;
        if (node.isObject()) {
            Iterator<Map.Entry<String, JsonNode>> campos = node.fields();
            while (campos.hasNext()) {
                Map.Entry<String, JsonNode> campo = campos.next();
                if (chaves.contains(normalizar(campo.getKey()))) return campo.getValue();
            }
            campos = node.fields();
            while (campos.hasNext()) {
                JsonNode achado = procurar(campos.next().getValue(), chaves);
                if (achado != null) return achado;
            }
        } else if (node.isArray()) {
            for (JsonNode filho : node) {
                JsonNode achado = procurar(filho, chaves);
                if (achado != null) return achado;
            }
        }
        return null;
    }

    private String normalizar(String valor) {
        return valor.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
    }

    private Set<String> chaves(String... nomes) {
        Set<String> resultado = new HashSet<>();
        for (String nome : nomes) resultado.add(normalizar(nome));
        return resultado;
    }

    private Double numero(JsonNode node, String... nomes) {
        JsonNode valor = procurar(node, chaves(nomes));
        if (valor != null && valor.isObject()) valor = procurar(valor, chaves("valor", "value", "percentual", "porcentagem", "celsius"));
        if (valor == null || valor.isNull()) return null;
        try {
            double numero = valor.isNumber() ? valor.asDouble() : Double.parseDouble(valor.asText().replace(',', '.'));
            return Double.isFinite(numero) ? numero : null;
        } catch (NumberFormatException erro) {
            return null;
        }
    }

    private Boolean booleano(JsonNode node, String... nomes) {
        JsonNode valor = procurar(node, chaves(nomes));
        if (valor != null && valor.isObject()) valor = procurar(valor, chaves("ligada", "ligado", "ativa", "ativo", "status", "value", "on"));
        if (valor == null || valor.isNull()) return null;
        if (valor.isBoolean()) return valor.asBoolean();
        String texto = valor.asText().toLowerCase(Locale.ROOT);
        if (Set.of("true", "1", "ligada", "ligado", "on", "ativa", "ativo", "irrigando").contains(texto)) return true;
        if (Set.of("false", "0", "desligada", "desligado", "off", "inativa", "inativo", "parada", "parado").contains(texto)) return false;
        return null;
    }

    private String texto(JsonNode node, String... nomes) {
        JsonNode valor = procurar(node, chaves(nomes));
        return valor == null || valor.isNull() ? null : valor.asText();
    }
}

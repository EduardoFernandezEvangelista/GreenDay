package br.com.senai.greenday.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import br.com.senai.greenday.dto.ConsultaEsp32DTO;
import br.com.senai.greenday.dto.Esp32EntradaDTO;
import br.com.senai.greenday.exception.ResourceNotFoundException;
import br.com.senai.greenday.model.Esp32;
import br.com.senai.greenday.model.RecursoEsp32;
import br.com.senai.greenday.model.Sensor;
import br.com.senai.greenday.repository.DadosSensorRepository;
import br.com.senai.greenday.repository.Esp32Repository;
import br.com.senai.greenday.repository.SensorRepository;
import br.com.senai.greenday.util.RedeLocal;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.io.IOException;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InterfaceAddress;
import java.net.NetworkInterface;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@Service
public class Esp32Service {

    private final Esp32Repository esp32Repository;
    private final PropriedadeService propriedadeService;
    private final SensorRepository sensorRepository;
    private final DadosSensorRepository dadosSensorRepository;
    private final RestClient restClient;
    private final ObjectMapper objectMapper;
    private final String deviceToken;

    public Esp32Service(Esp32Repository esp32Repository,
                        PropriedadeService propriedadeService,
                        SensorRepository sensorRepository,
                        DadosSensorRepository dadosSensorRepository,
                        @Qualifier("esp32RestClient") RestClient restClient,
                        ObjectMapper objectMapper,
                        @Value("${greenday.iot.device-token:}") String deviceToken) {
        this.esp32Repository = esp32Repository;
        this.propriedadeService = propriedadeService;
        this.sensorRepository = sensorRepository;
        this.dadosSensorRepository = dadosSensorRepository;
        this.restClient = restClient;
        this.objectMapper = objectMapper;
        this.deviceToken = deviceToken;
    }


    public Esp32 registrar(Long propriedadeId, Esp32 dispositivo) {
        if (dispositivo == null) throw new IllegalArgumentException("Informe os dados do dispositivo.");
        Esp32EntradaDTO dados = new Esp32EntradaDTO();
        dados.setApelido(dispositivo.getApelido());
        dados.setCodigoDispositivo(dispositivo.getCodigoDispositivo());
        dados.setEnderecoIp(dispositivo.getEnderecoIp());
        dados.setFirmwareVersao(dispositivo.getFirmwareVersao());
        return registrar(propriedadeId, dados);
    }

    /**
     * Cadastra ou reativa o ESP32. Quando o código ou o IP já existem na mesma
     * propriedade, o cadastro é reaproveitado para que o dispositivo não seja
     * duplicado e volte a ser reconhecido após a ativação.
     */
    public Esp32 registrar(Long propriedadeId, Esp32EntradaDTO dados) {
        if (dados == null) throw new IllegalArgumentException("Informe os dados do dispositivo.");
        String codigo = normalizarObrigatorio(dados.getCodigoDispositivo(), "codigoDispositivo");
        String ip = validarIpObrigatorio(dados.getEnderecoIp());
        String apelido = normalizarOpcional(dados.getApelido());
        String firmware = normalizarOpcional(dados.getFirmwareVersao());

        Esp32 dispositivo = encontrarParaReativar(propriedadeId, codigo, ip);
        if (dispositivo == null) dispositivo = Esp32.builder().build();

        dispositivo.setPropriedade(propriedadeService.buscarPorId(propriedadeId));
        dispositivo.setCodigoDispositivo(codigo);
        dispositivo.setEnderecoIp(ip);
        if (apelido != null) dispositivo.setApelido(apelido);
        if (firmware != null) dispositivo.setFirmwareVersao(firmware);
        aplicarReconhecimento(dispositivo, consultarStatus(ip));
        return esp32Repository.save(dispositivo);
    }

    private Esp32 encontrarParaReativar(Long propriedadeId, String codigo, String ip) {
        Esp32 existente = esp32Repository.findByCodigoDispositivo(codigo).orElse(null);
        if (existente == null) {
            List<Esp32> peloIp = esp32Repository.findByEnderecoIp(ip);
            if (!peloIp.isEmpty()) existente = peloIp.get(0);
        }
        if (existente == null) return null;
        Long proprietario = existente.getPropriedade() != null ? existente.getPropriedade().getId() : null;
        if (proprietario != null && !proprietario.equals(propriedadeId)) {
            throw new IllegalStateException(
                    "Este ESP32 já está cadastrado em outra propriedade. Use outro código/IP ou edite o cadastro existente.");
        }
        return existente;
    }

    /** Consulta usada no cadastro para confirmar que o ESP32 está ativo e responde com o token correto. */
    ConsultaEsp32DTO consultarStatus(String ip) {
        return consultar(ip, "status");
    }

    /** Grava o reconhecimento imediato; se o ESP32 ainda não respondeu, mantém o cadastro salvo. */
    void aplicarReconhecimento(Esp32 dispositivo, ConsultaEsp32DTO status) {
        if (status != null && status.isOnline()) {
            dispositivo.setOnline(true);
            dispositivo.setUltimoContato(status.getConsultadoEm() != null
                    ? status.getConsultadoEm() : LocalDateTime.now());
            dispositivo.setUltimoErroIoT(null);
            if (status.getDados() instanceof Map<?, ?> mapa) {
                String modo = texto(mapa.get("modoOperacao"), mapa.get("modo"));
                if (modo != null) dispositivo.setModoOperacao(modo);
                Boolean bomba = booleano(mapa.get("statusBomba"), mapa.get("bombaLigada"));
                if (bomba != null) {
                    dispositivo.setBombaLigada(bomba);
                    dispositivo.setBombaLigadaEm(bomba ? LocalDateTime.now() : null);
                }
                String versao = texto(mapa.get("firmwareVersao"), mapa.get("firmware"), mapa.get("versao"));
                if (versao != null) dispositivo.setFirmwareVersao(versao);
            }
        } else {
            dispositivo.setOnline(false);
            dispositivo.setUltimoContato(null);
            dispositivo.setUltimoErroIoT("Dispositivo salvo, mas ainda não respondeu. Ligue o ESP32 na mesma rede: " +
                    "o GreenDay o reconhecerá automaticamente em alguns segundos.");
        }
    }

    private String texto(Object... valores) {
        for (Object valor : valores) {
            if (valor != null && !String.valueOf(valor).isBlank()) return String.valueOf(valor).trim();
        }
        return null;
    }

    private Boolean booleano(Object... valores) {
        for (Object valor : valores) {
            if (valor instanceof Boolean resultado) return resultado;
            if (valor instanceof String texto) {
                String normalizado = texto.trim().toUpperCase(Locale.ROOT);
                if (Set.of("LIGADA", "LIGADO", "ON", "TRUE", "1").contains(normalizado)) return true;
                if (Set.of("DESLIGADA", "DESLIGADO", "OFF", "FALSE", "0").contains(normalizado)) return false;
            }
        }
        return null;
    }

    public List<Esp32> listarPorPropriedade(Long propriedadeId) {
        return esp32Repository.findByPropriedadeId(propriedadeId);
    }

    public Esp32 buscarDaPropriedade(Long id, Long propriedadeId) {
        return esp32Repository.findByIdAndPropriedadeId(id, propriedadeId)
                .orElseThrow(() -> new ResourceNotFoundException("ESP32 nao encontrado na propriedade informada."));
    }

    public Esp32 buscarDaPropriedadeComPropriedade(Long id, Long propriedadeId) {
        return esp32Repository.findByIdAndPropriedadeIdComPropriedade(id, propriedadeId)
                .orElseThrow(() -> new ResourceNotFoundException("ESP32 não encontrado na propriedade informada."));
    }

    public Esp32 atualizar(Long propriedadeId, Long id, Esp32EntradaDTO dados) {
        if (dados == null) throw new IllegalArgumentException("Informe os dados do dispositivo.");
        Esp32 dispositivo = buscarDaPropriedade(id, propriedadeId);
        dispositivo.setApelido(normalizarObrigatorio(dados.getApelido(), "apelido"));
        dispositivo.setEnderecoIp(validarIpOpcional(dados.getEnderecoIp()));
        String firmware = normalizarOpcional(dados.getFirmwareVersao());
        if (firmware != null) dispositivo.setFirmwareVersao(firmware);
        return esp32Repository.save(dispositivo);
    }

    /** Exclui o dispositivo e todo o histórico de leituras ligado a ele. */
    @Transactional
    public void excluir(Long propriedadeId, Long id) {
        Esp32 dispositivo = buscarDaPropriedade(id, propriedadeId);
        for (Sensor sensor : sensorRepository.findByEsp32Id(id)) {
            dadosSensorRepository.excluirPorSensor(sensor.getId());
            sensorRepository.delete(sensor);
        }
        esp32Repository.delete(dispositivo);
    }

    public ConsultaEsp32DTO consultar(String ipInformado, String recursoInformado) {
        String ip = validarIpOpcional(ipInformado);
        if (ip == null) throw new IllegalArgumentException("Cadastre o endereço IP do ESP32.");
        RecursoEsp32 recurso = RecursoEsp32.de(recursoInformado);
        LocalDateTime agora = LocalDateTime.now();
        String caminho = "/api/esp32/" + recurso.getCaminho();
        try {
            String corpo = restClient.get()
                    .uri("http://{ip}" + caminho, ip)
                    .header("X-GreenDay-Device-Key", deviceToken)
                    .retrieve()
                    .body(String.class);
            Object dados = (corpo == null || corpo.isBlank()) ? null : objectMapper.readValue(corpo, Object.class);
            return ConsultaEsp32DTO.builder().ip(ip).recurso(recurso.getCaminho())
                    .online(true).consultadoEm(agora).dados(dados).build();
        } catch (RestClientException | IOException e) {
            return ConsultaEsp32DTO.builder().ip(ip).recurso(recurso.getCaminho())
                    .online(false).consultadoEm(agora)
                    .erro("O ESP32 não respondeu. Confira se está ligado, se o IP está correto e se ambos estão na mesma rede.")
                    .build();
        }
    }

    public ConsultaEsp32DTO consultarSalvo(Long propriedadeId, Long id, String recurso) {
        Esp32 dispositivo = buscarDaPropriedade(id, propriedadeId);
        return consultar(dispositivo.getEnderecoIp(), recurso);
    }

    /**
     * Cadastramento facilitado: varre as redes locais do servidor em busca de ESP32.
     * Só aparecem dispositivos que responderem corretamente ao token do GreenDay.
     */
    public List<Map<String, Object>> descobrir() {
        Set<String> candidatos = enderecosDaRedeLocal();
        List<Map<String, Object>> encontrados = new ArrayList<>();
        if (candidatos.isEmpty()) return encontrados;
        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
            List<java.util.concurrent.Future<Map<String, Object>>> sondas = candidatos.stream()
                    .map(ip -> executor.submit(() -> sondar(ip)))
                    .toList();
            for (var sonda : sondas) {
                try {
                    Map<String, Object> achado = sonda.get();
                    if (achado != null) encontrados.add(achado);
                } catch (InterruptedException erro) {
                    Thread.currentThread().interrupt();
                    break;
                } catch (ExecutionException ignorado) {
                    // Endereço sem ESP32.
                }
            }
        }
        encontrados.sort(Comparator.comparing(item -> String.valueOf(item.get("ip"))));
        return encontrados;
    }

    /** Um endereço só é listado se responder como ESP32 com o token correto. */
    private Map<String, Object> sondar(String ip) {
        try {
            String corpo = restClient.get()
                    .uri("http://{ip}/api/esp32/status", ip)
                    .header("X-GreenDay-Device-Key", deviceToken)
                    .retrieve()
                    .body(String.class);
            if (corpo == null || !corpo.contains("dispositivo")) return null;
            Object dados = objectMapper.readValue(corpo, Object.class);
            if (!(dados instanceof Map<?, ?> mapa)) return null;
            Object nomeDispositivo = mapa.get("dispositivo");
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("ip", ip);
            item.put("dispositivo", nomeDispositivo != null ? String.valueOf(nomeDispositivo) : "ESP32");
            item.put("id", mapa.get("id"));
            return item;
        } catch (Exception erro) {
            return null;
        }
    }

    /** Monta a lista de IPs candidatos a partir das interfaces IPv4 privadas do servidor. */
    private Set<String> enderecosDaRedeLocal() {
        Set<String> candidatos = new LinkedHashSet<>();
        try {
            for (NetworkInterface rede : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!rede.isUp() || rede.isLoopback() || rede.isVirtual()) continue;
                for (InterfaceAddress endereco : rede.getInterfaceAddresses()) {
                    InetAddress enderecoIp = endereco.getAddress();
                    if (!(enderecoIp instanceof Inet4Address) || !enderecoIp.isSiteLocalAddress()) continue;
                    byte[] bytes = enderecoIp.getAddress();
                    String base = (bytes[0] & 0xFF) + "." + (bytes[1] & 0xFF) + "." + (bytes[2] & 0xFF) + ".";
                    for (int ultimo = 1; ultimo <= 254; ultimo++) candidatos.add(base + ultimo);
                }
            }
        } catch (Exception ignorado) {
            // Sem interfaces utilizáveis, não há como procurar.
        }
        return candidatos;
    }

    public ConsultaEsp32DTO controlarModo(Long propriedadeId, Long id, String modoInformado) {
        Esp32 dispositivo = buscarDaPropriedade(id, propriedadeId);
        String modo = normalizarModo(modoInformado);
        return executarControle(dispositivo.getEnderecoIp(), "/api/esp32/modo?valor=" + modo, "modo");
    }

    public ConsultaEsp32DTO controlarBomba(Long propriedadeId, Long id, boolean ligar) {
        Esp32 dispositivo = buscarDaPropriedade(id, propriedadeId);
        String valor = ligar ? "LIGAR" : "DESLIGAR";
        ConsultaEsp32DTO resultado = executarControle(dispositivo.getEnderecoIp(),
                "/api/esp32/bomba?valor=" + valor, "bomba");
        if (resultado.isOnline()) {
            dispositivo.setBombaLigada(ligar);
            dispositivo.setBombaLigadaEm(ligar ? LocalDateTime.now() : null);
            esp32Repository.save(dispositivo);
        }
        return resultado;
    }

    private ConsultaEsp32DTO executarControle(String ipInformado, String caminho, String recurso) {
        String ip = validarIpOpcional(ipInformado);
        if (ip == null) throw new IllegalArgumentException("Cadastre o endereço IP do ESP32.");
        LocalDateTime agora = LocalDateTime.now();
        try {
            String corpo = restClient.post().uri("http://{ip}" + caminho, ip)
                    .header("X-GreenDay-Device-Key", deviceToken)
                    .retrieve().body(String.class);
            Object dados = (corpo == null || corpo.isBlank()) ? null : objectMapper.readValue(corpo, Object.class);
            String mensagem = null;
            if (dados instanceof java.util.Map<?, ?> mapa && mapa.get("mensagem") != null) {
                mensagem = String.valueOf(mapa.get("mensagem"));
            }
            return ConsultaEsp32DTO.builder().ip(ip).recurso(recurso)
                    .online(true).consultadoEm(agora).dados(dados).mensagem(mensagem).build();
        } catch (RestClientException | IOException e) {
            return ConsultaEsp32DTO.builder().ip(ip).recurso(recurso)
                    .online(false).consultadoEm(agora)
                    .erro("Não foi possível enviar o comando ao ESP32. Verifique a conexão e o modo de operação.")
                    .build();
        }
    }

    private String normalizarModo(String modo) {
        if (modo == null || modo.isBlank()) throw new IllegalArgumentException("Informe AUTOMATICO ou MANUAL.");
        String valor = modo.trim().toUpperCase(Locale.ROOT);
        if (valor.equals("AUTO")) valor = "AUTOMATICO";
        if (!valor.equals("AUTOMATICO") && !valor.equals("MANUAL")) {
            throw new IllegalArgumentException("Modo inválido. Use AUTOMATICO ou MANUAL.");
        }
        return valor;
    }

    private String validarIpObrigatorio(String valor) {
        String ip = validarIpOpcional(valor);
        if (ip == null) throw new IllegalArgumentException("O campo enderecoIp é obrigatório.");
        return ip;
    }

    private String validarIpOpcional(String valor) {
        String ip = normalizarOpcional(valor);
        if (ip != null && !RedeLocal.ehRedeLocal(ip)) {
            throw new IllegalArgumentException("Informe um IPv4 privado válido, como 192.168.0.50.");
        }
        return ip;
    }

    private String normalizarObrigatorio(String valor, String campo) {
        String resultado = normalizarOpcional(valor);
        if (resultado == null) {
            throw new IllegalArgumentException("O campo " + campo + " é obrigatório.");
        }
        return resultado;
    }

    private String normalizarOpcional(String valor) {
        if (valor == null) return null;
        String resultado = valor.trim();
        return resultado.isBlank() ? null : resultado;
    }
}

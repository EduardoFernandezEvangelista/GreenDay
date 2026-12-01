package br.com.senai.greenday.service;

import br.com.senai.greenday.exception.ResourceNotFoundException;
import br.com.senai.greenday.model.DadosSensor;
import br.com.senai.greenday.model.Esp32;
import br.com.senai.greenday.model.Sensor;
import br.com.senai.greenday.repository.DadosSensorRepository;
import br.com.senai.greenday.repository.SensorRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class SensorService {

    private static final ZoneId ZONA_PROJETO = ZoneId.of("America/Sao_Paulo");

    private final SensorRepository sensorRepository;
    private final DadosSensorRepository dadosSensorRepository;
    private final PropriedadeService propriedadeService;
    private final Esp32Service esp32Service;

    public Sensor criar(Long propriedadeId, Sensor sensor) {
        sensor.setId(null);
        sensor.setPropriedade(propriedadeService.buscarPorId(propriedadeId));
        validarEAplicarUnidade(sensor);

        // Um sensor e seu ESP32 precisam pertencer � mesma propriedade.
        // Nunca confiamos no objeto enviado pelo frontend sem verificar essa rela��o.
        if (sensor.getEsp32() != null && sensor.getEsp32().getId() != null) {
            sensor.setEsp32(esp32Service.buscarDaPropriedade(sensor.getEsp32().getId(), propriedadeId));
        }

        return sensorRepository.save(sensor);
    }

    /**
     * Valida o tipo e aplica sua unidade correspondente.
     *
     * O servidor nunca confia em "unidadeMedida" enviada pelo cliente. A
     * unidade � uma propriedade derivada do tipo de sensor e, portanto, deve
     * ser determinada exclusivamente no domínio.
     */
    private void validarEAplicarUnidade(Sensor sensor) {
        if (sensor.getTipo() == null) {
            throw new IllegalArgumentException("O tipo do sensor � obrigatório.");
        }

        sensor.setUnidadeMedida(sensor.getTipo().getUnidadeMedida());
    }

    public List<Sensor> listarPorPropriedade(Long propriedadeId) {
        return sensorRepository.findByPropriedadeId(propriedadeId);
    }

    /**
     * Busca o sensor sempre no contexto da propriedade selecionada.
     *
     * Esse m�todo impede que um sensor de outra propriedade seja manipulado
     * usando apenas o ID do sensor.
     */
    public Sensor buscarDaPropriedade(Long id, Long propriedadeId) {
        return sensorRepository.findByIdAndPropriedadeId(id, propriedadeId)
                .orElseThrow(() -> new ResourceNotFoundException("Sensor nao encontrado na propriedade informada."));
    }

    public Sensor atualizar(Long propriedadeId, Long id, Sensor dados) {
        Sensor sensor = buscarDaPropriedade(id, propriedadeId);
        sensor.setNome(dados.getNome());
        sensor.setTipo(dados.getTipo());
        validarEAplicarUnidade(sensor);
        return sensorRepository.save(sensor);
    }

    public void excluir(Long propriedadeId, Long id) {
        sensorRepository.delete(buscarDaPropriedade(id, propriedadeId));
    }

    /** Cria o sensor vinculado ao ESP32 na primeira leitura e salva o histórico no modelo antigo. */
    @Transactional
    public void registrarLeituraIoT(Long esp32Id, Long propriedadeId,
                                    Sensor.Tipo tipo, Double valor, LocalDateTime medidoEm) {
        if (valor == null || !Double.isFinite(valor)) return;
        Esp32 dispositivo = esp32Service.buscarDaPropriedade(esp32Id, propriedadeId);
        Sensor sensor = sensorRepository.findFirstByEsp32IdAndTipo(esp32Id, tipo).orElseGet(() -> {
            Sensor novo = new Sensor();
            novo.setEsp32(dispositivo);
            novo.setPropriedade(propriedadeService.buscarPorId(propriedadeId));
            novo.setTipo(tipo);
            novo.setNome(tipo.getDescricao() + " - " + dispositivo.getApelido());
            novo.setUnidadeMedida(tipo.getUnidadeMedida());
            return novo;
        });
        sensor.setTipo(tipo);
        sensor.setUnidadeMedida(tipo.getUnidadeMedida());
        sensorRepository.save(sensor);
        dadosSensorRepository.save(DadosSensor.builder()
                .sensor(sensor).valor(valor)
                .medidoEm(medidoEm != null ? medidoEm : LocalDateTime.now())
                .build());
    }

    @Transactional
    public int limparHistoricoIoTAntesDe(LocalDateTime limite) {
        java.util.Set<Long> dispositivos = new java.util.HashSet<>();
        for (Sensor sensor : sensorRepository.findAll()) {
            if (sensor.getEsp32() != null) dispositivos.add(sensor.getEsp32().getId());
        }
        int removidos = 0;
        for (Long dispositivoId : dispositivos) {
            removidos += dadosSensorRepository.excluirHistoricoIoTAntigo(dispositivoId, limite);
        }
        return removidos;
    }

    public List<DadosSensor> historico(Long propriedadeId, Long sensorId) {
        // Primeiro validamos a propriedade; somente depois consultamos o histórico.
        buscarDaPropriedade(sensorId, propriedadeId);
        return dadosSensorRepository.findBySensorIdOrderByMedidoEmDesc(sensorId);
    }

    public Optional<Double> ultimaLeitura(Long propriedadeId, Long sensorId) {
        buscarDaPropriedade(sensorId, propriedadeId);
        return dadosSensorRepository.findFirstBySensorIdOrderByMedidoEmDesc(sensorId)
                .map(DadosSensor::getValor);
    }

    /** Monta a s�rie hist�rica a partir das leituras normalizadas do GreenDay. */
    public br.com.senai.greenday.dto.SensorGraficoDTO grafico(Long propriedadeId, Long sensorId, int horas) {
        Sensor sensor = buscarDaPropriedade(sensorId, propriedadeId);
        int janela = Math.max(1, Math.min(horas, 168));
        LocalDateTime fim = LocalDateTime.now();
        LocalDateTime inicio = fim.minusHours(janela);

        List<br.com.senai.greenday.dto.SensorGraficoDTO.Ponto> pontos = obterPontosGrafico(sensor, inicio, fim);

        return br.com.senai.greenday.dto.SensorGraficoDTO.builder()
                .sensorId(sensor.getId())
                .sensorNome(sensor.getNome())
                .tipo(sensor.getTipo() != null ? sensor.getTipo().name() : null)
                .unidadeMedida(sensor.getUnidadeMedidaDerivada())
                .fonte(sensor.getEsp32() != null ? "ESP32" : "LOCAL")
                .pontos(pontos)
                .build();
    }

    private List<br.com.senai.greenday.dto.SensorGraficoDTO.Ponto> obterPontosGrafico(
            Sensor sensor, LocalDateTime inicio, LocalDateTime fim) {
        List<DadosSensor> leituras = dadosSensorRepository
                .findBySensorIdAndMedidoEmBetween(sensor.getId(), inicio, fim).stream()
                .sorted(Comparator.comparing(DadosSensor::getMedidoEm))
                .toList();

        // Mantém o gráfico leve mesmo com leituras IoT a cada cinco segundos.
        int passo = Math.max(1, (int) Math.ceil(leituras.size() / 500.0));
        List<DadosSensor> amostradas = new ArrayList<>();
        for (int i = 0; i < leituras.size(); i += passo) amostradas.add(leituras.get(i));
        if (!leituras.isEmpty() && amostradas.get(amostradas.size() - 1) != leituras.get(leituras.size() - 1)) {
            amostradas.add(leituras.get(leituras.size() - 1));
        }

        return amostradas.stream()
                .map(d -> new br.com.senai.greenday.dto.SensorGraficoDTO.Ponto(
                        d.getMedidoEm().atZone(ZONA_PROJETO).toInstant().toEpochMilli(),
                        d.getValor(), d.getMedidoEm()))
                .toList();
    }

    /**
     * Retorna a �ltima umidade do solo disponível na propriedade, seja de
     * um sensor cadastrado manualmente ou de um sensor associado ao ESP32.
     */
    public Optional<Double> ultimaUmidadeSolo(Long propriedadeId) {
        return ultimaLeitura(propriedadeId, Sensor.Tipo.UMIDADE_SOLO).map(DadosSensor::getValor);
    }

    /** ?sltima leitura registrada de um tipo de sensor na propriedade. */
    public Optional<DadosSensor> ultimaLeitura(Long propriedadeId, Sensor.Tipo tipo) {
        return dadosSensorRepository
                .findFirstBySensorPropriedadeIdAndSensorTipoOrderByMedidoEmDesc(propriedadeId, tipo);
    }

    /**
     * S�rie dos �ltimos sete dias (hoje inclu�do) com a mídia di�ria de
     * umidade do solo e a quantidade de leituras coletadas por dia.
     * Dias sem leituras aparecem com mídia nula e contagem zero.
     */
    public List<Map<String, Object>> resumoSemanal(Long propriedadeId) {
        LocalDate hoje = LocalDate.now(ZONA_PROJETO);
        LocalDateTime inicio = hoje.minusDays(6).atStartOfDay();

        Map<String, Double> medias = new HashMap<>();
        for (Object[] linha : dadosSensorRepository.mediasDiarias(
                propriedadeId, Sensor.Tipo.UMIDADE_SOLO, inicio)) {
            medias.put(String.valueOf(linha[0]), ((Number) linha[1]).doubleValue());
        }

        Map<String, Long> contagens = new HashMap<>();
        for (Object[] linha : dadosSensorRepository.leiturasDiarias(propriedadeId, inicio)) {
            contagens.put(String.valueOf(linha[0]), ((Number) linha[1]).longValue());
        }

        String[] nomes = {"Dom", "Seg", "Ter", "Qua", "Qui", "Sex", "S�b"};
        List<Map<String, Object>> serie = new ArrayList<>(7);
        for (int i = 6; i >= 0; i--) {
            LocalDate dia = hoje.minusDays(i);
            String chave = dia.toString();
            Map<String, Object> ponto = new LinkedHashMap<>();
            ponto.put("dia", nomes[dia.getDayOfWeek().getValue() % 7]);
            ponto.put("data", chave);
            ponto.put("media", medias.get(chave));
            ponto.put("leituras", contagens.getOrDefault(chave, 0L));
            serie.add(ponto);
        }
        return serie;
    }
}

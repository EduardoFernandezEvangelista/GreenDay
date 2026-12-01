package br.com.senai.greenday.service;

import com.fasterxml.jackson.databind.JsonNode;
import br.com.senai.greenday.model.Clima;
import br.com.senai.greenday.model.Propriedade;
import br.com.senai.greenday.repository.PropriedadeRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.time.LocalDateTime;
import java.time.ZoneId;

/**
 * Integra o GreenDay com a API pública de meteorologia do Open-Meteo.
 *
 * <p>A classe é responsável por quatro tarefas principais:</p>
 * <ol>
 *     <li>garantir que a propriedade possua coordenadas válidas;</li>
 *     <li>consultar as condições atuais da localização daquela propriedade;</li>
 *     <li>validar a resposta externa antes de persistí-la;</li>
 *     <li>usar o último dado válido como cache quando a API externa falhar.</li>
 * </ol>
 *
 * <p>Um ponto importante do domínio é que o clima é sempre resolvido a partir
 * da propriedade recebida pelo método. Não existe um clima global compartilhado
 * entre fazendas. Isso evita que a troca de propriedade no dashboard apresente
 * os dados climáticos da fazenda anterior.</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ApiMeteorologicaService {

    private static final long CACHE_MINUTOS = 10;
    private static final ZoneId ZONA_PROJETO = ZoneId.of("America/Sao_Paulo");

    /** Limites de segurança usados para rejeitar valores meteorológicos absurdos. */
    private static final double TEMPERATURA_MINIMA_BRASIL = -20.0;
    private static final double TEMPERATURA_MAXIMA_BRASIL = 55.0;

    private final RestClient restClient;
    private final ClimaService climaService;
    private final LocalizacaoService localizacaoService;
    private final PropriedadeRepository propriedadeRepository;

    /**
     * Retorna o clima atual da propriedade informada.
     *
     * <p>A propriedade é o elemento que determina o contexto da consulta. Por isso
     * o método primeiro tenta garantir as coordenadas daquela fazenda, depois verifica
     * o cache exclusivo da mesma propriedade e somente então chama o Open-Meteo.</p>
     *
     * @param propriedade propriedade selecionada pelo usuário autenticado
     * @return último clima válido ou {@code null} quando não for possível localizar
     *         a propriedade no mapa e não houver um cache válido
     */
    public Clima obterAtualizado(Propriedade propriedade) {
        if (propriedade == null || propriedade.getId() == null) {
            return null;
        }

        Clima ultimo = climaService.ultimoOuNull(propriedade.getId());

        garantirCoordenadas(propriedade);

        if (!coordenadasValidas(propriedade)) {
            log.warn("Não foi possível obter coordenadas para a propriedade {} (CEP={}, cidade={}, UF={}).",
                    propriedade.getId(), propriedade.getCep(), propriedade.getCidade(), propriedade.getUf());
            return climaValido(ultimo) ? ultimo : null;
        }

        if (climaValido(ultimo) && !climaService.estaDesatualizado(ultimo, CACHE_MINUTOS)) {
            return ultimo;
        }

        try {
            return buscarEArmazenarClimaAtual(propriedade);
        } catch (RuntimeException ex) {
            log.warn("Falha ao consultar clima da propriedade {}: {}", propriedade.getId(), ex.getMessage());

            // A aplicação continua útil caso a API externa esteja temporariamente
            // indisponível. Só reutilizamos um registro que passou pela validação.
            return climaValido(ultimo) ? ultimo : null;
        }
    }

    /**
     * Garante que latitude e longitude da propriedade representem uma localização válida.
     *
     * <p>A ordem foi escolhida para corrigir o problema de propriedades diferentes:
     * primeiro usamos o CEP, que é a informação postal mais específica; se o CEP não
     * produzir coordenadas, usamos cidade + UF como segunda tentativa.</p>
     */
    private void garantirCoordenadas(Propriedade propriedade) {
        if (coordenadasValidas(propriedade)) {
            return;
        }

        try {
            var localizacao = localizacaoService.tentarGeocodificarPropriedade(
                    propriedade.getCep(),
                    propriedade.getCidade(),
                    propriedade.getUf()
            );

            if (localizacao == null
                    || localizacao.getLatitude() == null
                    || localizacao.getLongitude() == null) {
                return;
            }

            propriedade.setLatitude(localizacao.getLatitude());
            propriedade.setLongitude(localizacao.getLongitude());

            if (localizacao.getAltitude() != null) {
                propriedade.setAltitude(localizacao.getAltitude());
            }

            propriedadeRepository.save(propriedade);
        } catch (RuntimeException ex) {
            log.warn("Falha na geocodificação da propriedade {}: {}", propriedade.getId(), ex.getMessage());
        }
    }

    /**
     * Permite forçar uma nova leitura climática para uma propriedade específica.
     *
     * @param propriedade propriedade cuja localização será consultada
     * @return clima recém-consultado e persistido
     */
    public Clima buscarEArmazenarClimaAtual(Propriedade propriedade) {
        if (propriedade == null || propriedade.getId() == null) {
            throw new IllegalArgumentException("A propriedade informada é inválida.");
        }

        garantirCoordenadas(propriedade);

        if (!coordenadasValidas(propriedade)) {
            throw new IllegalArgumentException(
                    "A propriedade precisa possuir uma localização válida para consultar o clima."
            );
        }

        return consultarEConstruirClima(propriedade);
    }

    /**
     * Monta e executa a URL do Open-Meteo usando parâmetros explicitamente definidos.
     *
     * <p>O uso de {@link UriComponentsBuilder} evita problemas de concatenação manual
     * de parâmetros e deixa claro quais unidades o GreenDay espera receber.</p>
     */
    private Clima consultarEConstruirClima(Propriedade propriedade) {
        URI uri = UriComponentsBuilder
                .fromUriString("https://api.open-meteo.com/v1/forecast")
                .queryParam("latitude", propriedade.getLatitude())
                .queryParam("longitude", propriedade.getLongitude())
                .queryParam("current",
                        "temperature_2m,relative_humidity_2m,apparent_temperature,precipitation," +
                                "wind_speed_10m,wind_direction_10m,weather_code,cloud_cover")
                .queryParam("temperature_unit", "celsius")
                .queryParam("wind_speed_unit", "kmh")
                .queryParam("precipitation_unit", "mm")
                .queryParam("timezone", "auto")
                .queryParam("cell_selection", "land")
                .queryParam("forecast_days", 1)
                .build()
                .encode()
                .toUri();

        JsonNode resposta = restClient.get()
                .uri(uri)
                .retrieve()
                .body(JsonNode.class);

        if (resposta == null || resposta.path("error").asBoolean(false)) {
            String motivo = resposta != null ? resposta.path("reason").asText("resposta inválida") : "resposta vazia";
            throw new IllegalStateException("A API meteorológica retornou erro: " + motivo);
        }

        JsonNode current = resposta.path("current");
        if (!current.isObject()) {
            throw new IllegalStateException("A API meteorológica não retornou as condições atuais.");
        }

        Double temperatura = numero(current, "temperature_2m");
        Double umidade = numero(current, "relative_humidity_2m");
        Double temperaturaAparente = numero(current, "apparent_temperature");
        Double precipitacao = numero(current, "precipitation");
        Double velocidadeVento = numero(current, "wind_speed_10m");
        Double direcaoVento = numero(current, "wind_direction_10m");
        Double coberturaNuvens = numero(current, "cloud_cover");
        int codigoTempo = inteiro(current, "weather_code", -1);

        validarRespostaMeteorologica(
                temperatura,
                temperaturaAparente,
                umidade,
                precipitacao,
                velocidadeVento,
                direcaoVento,
                coberturaNuvens,
                codigoTempo
        );

        Clima clima = Clima.builder()
                .propriedade(propriedade)
                .temperaturaCelsius(temperatura)
                .temperaturaAparenteCelsius(temperaturaAparente)
                .umidadeRelativa(umidade)
                .precipitacaoMm(precipitacao)
                .velocidadeVentoKmh(velocidadeVento)
                .direcaoVentoGraus(direcaoVento)
                .coberturaNuvensPercentual(coberturaNuvens)
                .descricao(descricao(codigoTempo))
                .coletadoEm(LocalDateTime.now(ZONA_PROJETO))
                .build();

        return climaService.registrar(propriedade.getId(), clima);
    }

    private Double numero(JsonNode objeto, String campo) {
        JsonNode valor = objeto.get(campo);
        return valor != null && valor.isNumber() ? valor.doubleValue() : null;
    }

    private int inteiro(JsonNode objeto, String campo, int padrao) {
        JsonNode valor = objeto.get(campo);
        return valor != null && valor.isNumber() ? valor.intValue() : padrao;
    }

    /**
     * Valida cada variável antes que ela alcance o banco de dados.
     *
     * <p>Os limites não pretendem ser uma previsão agronômica. Eles existem para
     * impedir que uma resposta corrompida, uma coordenada errada ou uma falha de
     * integração grave valores evidentemente impossíveis no histórico.</p>
     */
    private void validarRespostaMeteorologica(
            Double temperatura,
            Double temperaturaAparente,
            Double umidade,
            Double precipitacao,
            Double velocidadeVento,
            Double direcaoVento,
            Double coberturaNuvens,
            int codigoTempo) {

        if (!faixa(temperatura, TEMPERATURA_MINIMA_BRASIL, TEMPERATURA_MAXIMA_BRASIL)) {
            throw new IllegalStateException("Temperatura meteorológica inválida: " + temperatura);
        }

        if (temperaturaAparente != null
                && !faixa(temperaturaAparente,
                TEMPERATURA_MINIMA_BRASIL - 15,
                TEMPERATURA_MAXIMA_BRASIL + 10)) {
            throw new IllegalStateException("Temperatura aparente inválida: " + temperaturaAparente);
        }

        if (!faixa(umidade, 0, 100)) {
            throw new IllegalStateException("Umidade relativa inválida: " + umidade);
        }

        if (precipitacao != null && (!Double.isFinite(precipitacao) || precipitacao < 0)) {
            throw new IllegalStateException("Precipitação inválida: " + precipitacao);
        }

        if (velocidadeVento != null
                && (!Double.isFinite(velocidadeVento) || velocidadeVento < 0 || velocidadeVento > 300)) {
            throw new IllegalStateException("Velocidade do vento inválida: " + velocidadeVento);
        }

        if (direcaoVento != null
                && (!Double.isFinite(direcaoVento) || direcaoVento < 0 || direcaoVento > 360)) {
            throw new IllegalStateException("Direção do vento inválida: " + direcaoVento);
        }

        if (coberturaNuvens != null && !faixa(coberturaNuvens, 0, 100)) {
            throw new IllegalStateException("Cobertura de nuvens inválida: " + coberturaNuvens);
        }

        if (codigoTempo < 0 || codigoTempo > 99) {
            throw new IllegalStateException("Código meteorológico inválido: " + codigoTempo);
        }
    }

    private boolean climaValido(Clima clima) {
        if (clima == null || clima.getColetadoEm() == null) {
            return false;
        }

        return faixa(clima.getTemperaturaCelsius(), TEMPERATURA_MINIMA_BRASIL, TEMPERATURA_MAXIMA_BRASIL)
                && faixa(clima.getUmidadeRelativa(), 0, 100)
                && (clima.getPrecipitacaoMm() == null
                || (Double.isFinite(clima.getPrecipitacaoMm()) && clima.getPrecipitacaoMm() >= 0))
                && (clima.getVelocidadeVentoKmh() == null
                || (Double.isFinite(clima.getVelocidadeVentoKmh()) && clima.getVelocidadeVentoKmh() >= 0));
    }

    private boolean coordenadasValidas(Propriedade propriedade) {
        if (propriedade == null
                || propriedade.getLatitude() == null
                || propriedade.getLongitude() == null) {
            return false;
        }

        double latitude = propriedade.getLatitude();
        double longitude = propriedade.getLongitude();

        // O GreenDay é voltado ao território brasileiro. Além da validação geográfica
        // universal, usamos os limites aproximados do Brasil para detectar coordenadas
        // claramente erradas salvas em versões anteriores do cadastro.
        return Double.isFinite(latitude)
                && Double.isFinite(longitude)
                && latitude >= -34.0
                && latitude <= 6.0
                && longitude >= -74.0
                && longitude <= -32.0;
    }

    private boolean faixa(Double valor, double minimo, double maximo) {
        return valor != null
                && Double.isFinite(valor)
                && valor >= minimo
                && valor <= maximo;
    }

    /** Converte o código WMO retornado pela API em uma descrição em português. */
    private String descricao(int code) {
        return switch (code) {
            case 0 -> "Céu limpo";
            case 1, 2 -> "Parcialmente nublado";
            case 3 -> "Nublado";
            case 45, 48 -> "Neblina";
            case 51, 53, 55, 56, 57 -> "Garoa";
            case 61, 63, 65, 66, 67, 80, 81, 82 -> "Chuva";
            case 71, 73, 75, 77, 85, 86 -> "Neve";
            case 95, 96, 99 -> "Trovoadas";
            default -> "Condições atuais";
        };
    }
}

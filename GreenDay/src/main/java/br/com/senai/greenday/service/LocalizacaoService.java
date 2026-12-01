package br.com.senai.greenday.service;

import br.com.senai.greenday.dto.LocalizacaoDTO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.util.List;
import java.util.Map;

/**
 * Centraliza as integrações de localização usadas pelo GreenDay.
 *
 * <p>O ViaCEP é a fonte dos dados postais. O Open-Meteo Geocoding é utilizado
 * para transformar CEP ou cidade/UF em coordenadas que possam alimentar a API
 * meteorológica. A busca foi projetada com fallback para que uma falha do
 * geocodificador não destrua os dados postais já obtidos pelo CEP.</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class LocalizacaoService {

    private final RestClient restClient;

    /**
     * Consulta o CEP no ViaCEP e devolve endereço + localização aproximada.
     *
     * @param cepInformado CEP digitado no cadastro da propriedade
     * @return dados postais e, quando possível, coordenadas
     */
    public LocalizacaoDTO consultarCep(String cepInformado) {
        String cep = normalizarCep(cepInformado);

        URI uri = UriComponentsBuilder
                .fromUriString("https://viacep.com.br/ws/{cep}/json/")
                .buildAndExpand(cep)
                .toUri();

        Map<String, Object> endereco = restClient.get()
                .uri(uri)
                .retrieve()
                .body(Map.class);

        if (endereco == null || Boolean.TRUE.equals(endereco.get("erro"))) {
            throw new IllegalArgumentException("CEP não encontrado.");
        }

        String cidade = texto(endereco.get("localidade"));
        String uf = texto(endereco.get("uf"));

        // Para o clima, tentamos primeiro o próprio CEP, pois ele é mais específico
        // que apenas a cidade. Caso o geocoder não encontre o código postal, caímos
        // para cidade + UF logo abaixo.
        Coordenadas coordenadas = geocodificar(cep, cidade, uf);

        return LocalizacaoDTO.builder()
                .cep(texto(endereco.get("cep")))
                .logradouro(texto(endereco.get("logradouro")))
                .complemento(texto(endereco.get("complemento")))
                .bairro(texto(endereco.get("bairro")))
                .cidade(cidade)
                .uf(uf)
                .estado(texto(endereco.get("estado")))
                .regiao(texto(endereco.get("regiao")))
                .ibge(texto(endereco.get("ibge")))
                .ddd(texto(endereco.get("ddd")))
                .latitude(coordenadas != null ? coordenadas.latitude() : null)
                .longitude(coordenadas != null ? coordenadas.longitude() : null)
                .altitude(coordenadas != null ? coordenadas.altitude() : null)
                .build();
    }

    /**
     * Tenta resolver uma propriedade que já foi cadastrada mas ainda não possui
     * latitude/longitude. O CEP é priorizado para manter o clima coerente com a
     * localidade da fazenda.
     */
    public LocalizacaoDTO tentarGeocodificarPropriedade(String cep, String cidade, String uf) {
        Coordenadas coordenadas = geocodificar(cep, cidade, uf);

        if (coordenadas == null
                || coordenadas.latitude() == null
                || coordenadas.longitude() == null) {
            return null;
        }

        return LocalizacaoDTO.builder()
                .cep(normalizarCepSilencioso(cep))
                .cidade(cidade)
                .uf(uf)
                .latitude(coordenadas.latitude())
                .longitude(coordenadas.longitude())
                .altitude(coordenadas.altitude())
                .build();
    }

    /** Mantém compatibilidade com o método utilizado por versões anteriores. */
    public LocalizacaoDTO tentarGeocodificarLocalidade(String cidade, String uf) {
        return tentarGeocodificarPropriedade(null, cidade, uf);
    }

    /**
     * Executa duas estratégias em ordem: CEP e cidade/UF.
     */
    private Coordenadas geocodificar(String cep, String cidade, String uf) {
        if (cep != null && !cep.isBlank()) {
            Coordenadas porCep = lerPrimeiroResultado(
                    montarGeocodingUri(cep, null)
            );
            if (coordenadasCompletas(porCep)) {
                return porCep;
            }
        }

        if (cidade == null || cidade.isBlank()) {
            return null;
        }

        String contexto = uf != null && !uf.isBlank()
                ? cidade.trim() + ", " + uf.trim()
                : cidade.trim() + ", Brasil";

        Coordenadas porCidade = lerPrimeiroResultado(
                montarGeocodingUri(contexto, null)
        );

        return coordenadasCompletas(porCidade) ? porCidade : null;
    }

    private URI montarGeocodingUri(String nome, String countryCode) {
        UriComponentsBuilder builder = UriComponentsBuilder
                .fromUriString("https://geocoding-api.open-meteo.com/v1/search")
                .queryParam("name", nome)
                .queryParam("count", 1)
                .queryParam("language", "pt")
                .queryParam("format", "json")
                .queryParam("countryCode", countryCode == null ? "BR" : countryCode);

        return builder.build().encode().toUri();
    }

    @SuppressWarnings("unchecked")
    private Coordenadas lerPrimeiroResultado(URI uri) {
        try {
            Map<String, Object> resposta = restClient.get()
                    .uri(uri)
                    .retrieve()
                    .body(Map.class);

            Object rawResults = resposta != null ? resposta.get("results") : null;
            if (!(rawResults instanceof List<?> results) || results.isEmpty()) {
                return null;
            }

            Object primeiro = results.get(0);
            if (!(primeiro instanceof Map<?, ?> map)) {
                return null;
            }

            String countryCode = map.get("country_code") == null
                    ? null
                    : String.valueOf(map.get("country_code"));

            if (countryCode != null && !"BR".equalsIgnoreCase(countryCode)) {
                return null;
            }

            return new Coordenadas(
                    numero(map.get("latitude")),
                    numero(map.get("longitude")),
                    numero(map.get("elevation"))
            );
        } catch (RuntimeException ex) {
            log.warn("Falha ao geocodificar {}: {}", uri, ex.getMessage());
            return null;
        }
    }

    private boolean coordenadasCompletas(Coordenadas coordenadas) {
        return coordenadas != null
                && coordenadas.latitude() != null
                && coordenadas.longitude() != null
                && Double.isFinite(coordenadas.latitude())
                && Double.isFinite(coordenadas.longitude());
    }

    private Double numero(Object valor) {
        return valor instanceof Number number ? number.doubleValue() : null;
    }

    private String texto(Object valor) {
        return valor == null ? null : String.valueOf(valor).trim();
    }

    private String normalizarCep(String cep) {
        if (cep == null) {
            throw new IllegalArgumentException("Informe o CEP.");
        }

        String somenteNumeros = cep.replaceAll("\\D", "");
        if (somenteNumeros.length() != 8) {
            throw new IllegalArgumentException("O CEP deve possuir 8 dígitos.");
        }

        return somenteNumeros;
    }

    private String normalizarCepSilencioso(String cep) {
        if (cep == null || cep.isBlank()) {
            return null;
        }

        String somenteNumeros = cep.replaceAll("\\D", "");
        return somenteNumeros.length() == 8 ? somenteNumeros : null;
    }

    /** Representa coordenadas e elevação retornadas pelo serviço geográfico. */
    private record Coordenadas(Double latitude, Double longitude, Double altitude) {
    }
}

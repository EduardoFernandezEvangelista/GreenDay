package br.com.senai.greenday.service;

import br.com.senai.greenday.dto.LocalizacaoDTO;
import br.com.senai.greenday.exception.ResourceNotFoundException;
import br.com.senai.greenday.model.Propriedade;
import br.com.senai.greenday.model.Usuario;
import br.com.senai.greenday.repository.PropriedadeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;

import java.util.List;

@Service
@RequiredArgsConstructor
public class PropriedadeService {

    private final PropriedadeRepository propriedadeRepository;
    private final LocalizacaoService localizacaoService;

    /**
     * Cria uma propriedade vinculada obrigatoriamente ao usuário autenticado.
     *
     * Quando há CEP, o servidor consulta a localização e completa os campos de
     * endereço. Se latitude/longitude ainda não foram informadas, aproveitamos
     * as coordenadas aproximadas da localidade retornadas pela geocodificação.
     *
     * Assim, o clima consegue funcionar mesmo que o usuário não tenha digitado
     * coordenadas manualmente.
     */
    public Propriedade criar(Propriedade propriedade, Usuario proprietario) {
        if (proprietario == null) {
            throw new IllegalStateException("Usuário não autenticado.");
        }

        propriedade.setId(null);
        propriedade.setProprietario(proprietario);
        normalizarEDerivarLocalizacao(propriedade, true);
        validarDadosBasicos(propriedade);
        return propriedadeRepository.save(propriedade);
    }

    public List<Propriedade> listarPorUsuario(Long usuarioId) {
        return propriedadeRepository.findByProprietarioId(usuarioId);
    }

    public Propriedade buscarPorId(Long id) {
        return propriedadeRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Propriedade não encontrada: " + id));
    }

    public Propriedade buscarDoUsuario(Long id, Usuario usuario) {
        Propriedade propriedade = buscarPorId(id);
        if (usuario == null || propriedade.getProprietario() == null
                || !propriedade.getProprietario().getId().equals(usuario.getId())) {
            throw new ResourceNotFoundException("Propriedade não encontrada.");
        }
        return propriedade;
    }

    public Propriedade atualizar(Long id, Propriedade dados, Usuario usuario) {
        Propriedade propriedade = buscarDoUsuario(id, usuario);
        String cepAnterior = propriedade.getCep();
        String novoCep = normalizarCep(dados.getCep());
        boolean cepMudou = novoCep != null && !novoCep.equals(cepAnterior);

        propriedade.setNome(dados.getNome());
        propriedade.setCep(novoCep);
        propriedade.setEndereco(dados.getEndereco());
        propriedade.setComplemento(dados.getComplemento());
        propriedade.setBairro(dados.getBairro());
        propriedade.setCidade(dados.getCidade());
        propriedade.setEstado(dados.getEstado());
        propriedade.setRegiao(dados.getRegiao());
        propriedade.setUf(normalizarUf(dados.getUf(), dados.getEstado()));
        propriedade.setCodigoIbge(dados.getCodigoIbge());
        propriedade.setDdd(dados.getDdd());
        propriedade.setDescricao(dados.getDescricao());
        propriedade.setAreaHectares(dados.getAreaHectares());
        propriedade.setLatitude(dados.getLatitude());
        propriedade.setLongitude(dados.getLongitude());
        propriedade.setAltitude(dados.getAltitude());

        normalizarEDerivarLocalizacao(propriedade, cepMudou);
        validarDadosBasicos(propriedade);
        return propriedadeRepository.save(propriedade);
    }

    public void excluir(Long id, Usuario usuario) {
        propriedadeRepository.delete(buscarDoUsuario(id, usuario));
    }

    private void normalizarEDerivarLocalizacao(Propriedade propriedade, boolean substituirDadosDerivados) {
        propriedade.setCep(normalizarCep(propriedade.getCep()));
        if (propriedade.getCep() == null) {
            propriedade.setUf(normalizarUf(propriedade.getUf(), propriedade.getEstado()));
            return;
        }

        try {
            LocalizacaoDTO localizacao = localizacaoService.consultarCep(propriedade.getCep());

            // Na criação ou quando o CEP mudou, o CEP passa a ser a fonte de
            // verdade dos dados postais. Isso evita manter uma cidade antiga
            // depois que o usuário altera o CEP da propriedade.
            if (substituirDadosDerivados || vazio(propriedade.getEndereco())) propriedade.setEndereco(localizacao.getLogradouro());
            if (substituirDadosDerivados || vazio(propriedade.getComplemento())) propriedade.setComplemento(localizacao.getComplemento());
            if (substituirDadosDerivados || vazio(propriedade.getBairro())) propriedade.setBairro(localizacao.getBairro());
            if (substituirDadosDerivados || vazio(propriedade.getCidade())) propriedade.setCidade(localizacao.getCidade());
            if (substituirDadosDerivados || vazio(propriedade.getEstado())) propriedade.setEstado(localizacao.getEstado());
            if (substituirDadosDerivados || vazio(propriedade.getRegiao())) propriedade.setRegiao(localizacao.getRegiao());
            if (substituirDadosDerivados || vazio(propriedade.getUf())) propriedade.setUf(localizacao.getUf());
            if (substituirDadosDerivados || vazio(propriedade.getCodigoIbge())) propriedade.setCodigoIbge(localizacao.getIbge());
            if (substituirDadosDerivados || vazio(propriedade.getDdd())) propriedade.setDdd(localizacao.getDdd());
            if (substituirDadosDerivados || propriedade.getLatitude() == null) propriedade.setLatitude(localizacao.getLatitude());
            if (substituirDadosDerivados || propriedade.getLongitude() == null) propriedade.setLongitude(localizacao.getLongitude());
            if (substituirDadosDerivados || propriedade.getAltitude() == null) propriedade.setAltitude(localizacao.getAltitude());
        } catch (RestClientException ex) {
            // Falha de rede em serviço externo não deve impedir o cadastro.
            // O usuário ainda pode salvar os dados manualmente e completar a
            // localização depois. CEP inválido continua sendo tratado pelo
            // LocalizacaoService como IllegalArgumentException.
        }
    }

    private void validarDadosBasicos(Propriedade propriedade) {
        if (propriedade.getNome() == null || propriedade.getNome().isBlank()) {
            throw new IllegalArgumentException("O nome da propriedade é obrigatório.");
        }
        if (propriedade.getAreaHectares() != null && propriedade.getAreaHectares() < 0) {
            throw new IllegalArgumentException("A área da propriedade não pode ser negativa.");
        }
        if (propriedade.getLatitude() != null
                && (propriedade.getLatitude() < -90 || propriedade.getLatitude() > 90)) {
            throw new IllegalArgumentException("A latitude deve estar entre -90 e 90.");
        }
        if (propriedade.getLongitude() != null
                && (propriedade.getLongitude() < -180 || propriedade.getLongitude() > 180)) {
            throw new IllegalArgumentException("A longitude deve estar entre -180 e 180.");
        }
    }

    private String normalizarUf(String uf, String estado) {
        if (uf != null && !uf.isBlank()) {
            String valor = uf.trim().toUpperCase().replaceAll("[^A-Z]", "");
            return valor.length() == 2 ? valor : null;
        }

        if (estado == null || estado.isBlank()) return null;

        String valor = estado.trim().toLowerCase();
        return switch (valor) {
            case "acre" -> "AC";
            case "alagoas" -> "AL";
            case "amapá", "amapa" -> "AP";
            case "amazonas" -> "AM";
            case "bahia" -> "BA";
            case "ceará", "ceara" -> "CE";
            case "distrito federal" -> "DF";
            case "espírito santo", "espirito santo" -> "ES";
            case "goiás", "goias" -> "GO";
            case "maranhão", "maranhao" -> "MA";
            case "minas gerais" -> "MG";
            case "mato grosso do sul" -> "MS";
            case "mato grosso" -> "MT";
            case "pará", "para" -> "PA";
            case "paraíba", "paraiba" -> "PB";
            case "pernambuco" -> "PE";
            case "piauí", "piaui" -> "PI";
            case "paraná", "parana" -> "PR";
            case "rio de janeiro" -> "RJ";
            case "rio grande do norte" -> "RN";
            case "rio grande do sul" -> "RS";
            case "rondônia", "rondonia" -> "RO";
            case "roraima" -> "RR";
            case "santa catarina" -> "SC";
            case "são paulo", "sao paulo" -> "SP";
            case "sergipe" -> "SE";
            case "tocantins" -> "TO";
            default -> valor.length() == 2 ? valor.toUpperCase() : null;
        };
    }

    private boolean vazio(String valor) {
        return valor == null || valor.isBlank();
    }

    private String normalizarCep(String cep) {
        if (cep == null || cep.isBlank()) return null;

        String somenteNumeros = cep.replaceAll("\\D", "");
        if (somenteNumeros.length() != 8) {
            throw new IllegalArgumentException("O CEP deve possuir 8 dígitos.");
        }

        return somenteNumeros;
    }
}

package br.com.senai.greenday.service;

import br.com.senai.greenday.exception.ResourceNotFoundException;
import br.com.senai.greenday.model.Clima;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

/**
 * Regras do domínio para armazenamento e consulta do histórico meteorológico.
 */
@Service
@RequiredArgsConstructor
public class ClimaService {

    private static final ZoneId ZONA_PROJETO = ZoneId.of("America/Sao_Paulo");

    private final br.com.senai.greenday.repository.ClimaRepository climaRepository;
    private final PropriedadeService propriedadeService;

    /**
     * Persiste somente um clima que respeite os limites básicos do domínio.
     * A validação evita que dados inválidos vindos de APIs externas ou de outras
     * integrações contaminem o histórico da propriedade.
     */
    public Clima registrar(Long propriedadeId, Clima clima) {
        validarClima(clima);
        clima.setPropriedade(propriedadeService.buscarPorId(propriedadeId));
        return climaRepository.save(clima);
    }

    /**
     * O histórico público para a aplicação descarta registros claramente inválidos
     * que eventualmente tenham sido gravados por versões antigas do sistema.
     */
    public List<Clima> historico(Long propriedadeId) {
        return climaRepository.findByPropriedadeIdOrderByColetadoEmDesc(propriedadeId)
                .stream()
                .filter(this::climaValido)
                .toList();
    }

    /** Busca o último registro válido da propriedade. */
    public Clima ultimo(Long propriedadeId) {
        return historico(propriedadeId).stream()
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Nenhum dado climático válido para a propriedade " + propriedadeId));
    }

    /** Busca o último registro válido sem lançar exceção quando não houver dados. */
    public Clima ultimoOuNull(Long propriedadeId) {
        return historico(propriedadeId).stream().findFirst().orElse(null);
    }

    public boolean estaDesatualizado(Clima clima, long minutos) {
        if (clima == null || clima.getColetadoEm() == null) {
            return true;
        }

        // Registros futuros podem existir por inconsistência de versões antigas.
        // Nesse caso tratamos o dado como desatualizado para forçar nova coleta,
        // em vez de confiar indefinidamente em um timestamp incoerente.
        Duration idade = Duration.between(clima.getColetadoEm(), LocalDateTime.now(ZONA_PROJETO));
        return idade.isNegative() || idade.toMinutes() >= minutos;
    }

    private void validarClima(Clima clima) {
        if (clima == null) {
            throw new IllegalArgumentException("O clima não pode ser nulo.");
        }

        if (!climaValido(clima)) {
            throw new IllegalArgumentException("Os dados meteorológicos recebidos são inválidos.");
        }
    }

    private boolean climaValido(Clima clima) {
        if (clima == null) return false;

        return faixa(clima.getTemperaturaCelsius(), -20, 55)
                && faixa(clima.getUmidadeRelativa(), 0, 100)
                && (clima.getPrecipitacaoMm() == null || clima.getPrecipitacaoMm() >= 0)
                && (clima.getVelocidadeVentoKmh() == null || clima.getVelocidadeVentoKmh() >= 0);
    }

    private boolean faixa(Double valor, double minimo, double maximo) {
        return valor != null && Double.isFinite(valor) && valor >= minimo && valor <= maximo;
    }
}

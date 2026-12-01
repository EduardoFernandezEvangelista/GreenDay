package br.com.senai.greenday.service;

import br.com.senai.greenday.exception.ResourceNotFoundException;
import br.com.senai.greenday.model.Alerta;
import br.com.senai.greenday.model.Propriedade;
import br.com.senai.greenday.repository.AlertaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class AlertaService {

    private final AlertaRepository alertaRepository;
    private final PropriedadeService propriedadeService;

    public Alerta criar(Long propriedadeId, Alerta.Tipo tipo, Alerta.Severidade severidade, String mensagem) {
        Propriedade propriedade = propriedadeService.buscarPorId(propriedadeId);
        Alerta alerta = Alerta.builder()
                .propriedade(propriedade)
                .tipo(tipo)
                .severidade(severidade)
                .mensagem(mensagem)
                .build();
        return alertaRepository.save(alerta);
    }

    public List<Alerta> listarPorPropriedade(Long propriedadeId) {
        return alertaRepository.findByPropriedadeIdOrderByCriadoEmDesc(propriedadeId);
    }

    public List<Alerta> listarNaoLidos(Long propriedadeId) {
        return alertaRepository.findByPropriedadeIdAndLidoFalse(propriedadeId);
    }

    /**
     * Marca como lido apenas um alerta da propriedade que está em contexto.
     * Assim, o ID do alerta sozinho não é suficiente para alterar outro registro.
     */
    public Alerta marcarComoLido(Long propriedadeId, Long id) {
        Alerta alerta = alertaRepository.findByIdAndPropriedadeId(id, propriedadeId)
                .orElseThrow(() -> new ResourceNotFoundException("Alerta nao encontrado na propriedade informada."));
        alerta.setLido(true);
        return alertaRepository.save(alerta);
    }

    /** Evita repetir o mesmo alerta enquanto ainda existir um não lido do mesmo tipo. */
    public Alerta criarSeNaoExistir(Long propriedadeId, Alerta.Tipo tipo,
                                    Alerta.Severidade severidade, String mensagem) {
        if (alertaRepository.existsByPropriedadeIdAndTipoAndLidoFalse(propriedadeId, tipo)) {
            return null;
        }
        return criar(propriedadeId, tipo, severidade, mensagem);
    }

    /** Verifica leituras de sensores e gera alertas automaticos de umidade critica. */
    public void avaliarUmidadeSolo(Long propriedadeId, double umidadePercentual) {
        if (umidadePercentual < 20) {
            criarSeNaoExistir(propriedadeId, Alerta.Tipo.SECA, Alerta.Severidade.ALTA,
                    "Umidade do solo critica: " + umidadePercentual + "%. Considere irrigar.");
        } else if (umidadePercentual > 90) {
            criarSeNaoExistir(propriedadeId, Alerta.Tipo.UMIDADE_ALTA, Alerta.Severidade.MEDIA,
                    "Umidade do solo muito alta: " + umidadePercentual + "%. Risco de encharcamento.");
        }
    }

    /** Avisa quando o ESP32 está offline ou parou de enviar telemetria. */
    public void avaliarConexaoIoT(Long propriedadeId, String apelido, boolean online,
                                  LocalDateTime ultimoContato, String erro) {
        String nome = apelido == null || apelido.isBlank() ? "ESP32" : apelido.trim();
        if (!online) {
            String detalhe = erro == null || erro.isBlank()
                    ? "Verifique se está ligado, o Wi-Fi e o IP cadastrado." : erro;
            criarSeNaoExistir(propriedadeId, Alerta.Tipo.DISPOSITIVO_OFFLINE, Alerta.Severidade.ALTA,
                    "Dispositivo " + nome + " offline. " + detalhe);
            return;
        }
        if (ultimoContato != null && ultimoContato.isBefore(LocalDateTime.now().minusMinutes(15))) {
            criarSeNaoExistir(propriedadeId, Alerta.Tipo.DISPOSITIVO_OFFLINE, Alerta.Severidade.MEDIA,
                    "Dispositivo " + nome + " sem telemetria recente desde "
                            + ultimoContato.format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")) + ".");
        }
    }
}

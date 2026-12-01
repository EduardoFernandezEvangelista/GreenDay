package br.com.senai.greenday.service;

import br.com.senai.greenday.exception.ResourceNotFoundException;
import br.com.senai.greenday.model.Esp32;
import br.com.senai.greenday.model.Esp32Leitura;
import br.com.senai.greenday.repository.Esp32LeituraRepository;
import br.com.senai.greenday.repository.Esp32Repository;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.beans.factory.annotation.Value;
import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class Esp32LeituraService {
    private final Esp32Repository esp32Repository;
    private final Esp32LeituraRepository leituraRepository;
    private final SensorService sensorService;

    @Value("${greenday.iot.retention-days:30}")
    private int diasRetencao;

    @Transactional
    public void registrar(Long dispositivoId, boolean online, Boolean bombaLigada,
                          String modoOperacao, String erro, LocalDateTime coletadoEm) {
        Esp32 dispositivo = esp32Repository.findById(dispositivoId)
                .orElseThrow(() -> new ResourceNotFoundException("ESP32 não encontrado."));
        LocalDateTime instante = coletadoEm != null ? coletadoEm : LocalDateTime.now();
        dispositivo.setOnline(online);
        dispositivo.setUltimoErroIoT(erro);
        if (online) {
            dispositivo.setUltimoContato(instante);
            if (bombaLigada != null) {
                boolean estavaLigada = Boolean.TRUE.equals(dispositivo.getBombaLigada());
                dispositivo.setBombaLigada(bombaLigada);
                if (bombaLigada && !estavaLigada) dispositivo.setBombaLigadaEm(instante);
                if (!bombaLigada) dispositivo.setBombaLigadaEm(null);
            }
            if (modoOperacao != null && !modoOperacao.isBlank()) dispositivo.setModoOperacao(modoOperacao);
        }
        esp32Repository.save(dispositivo);
        leituraRepository.save(Esp32Leitura.builder()
                .esp32(dispositivo)
                .online(online)
                .bombaLigada(bombaLigada)
                .modoOperacao(modoOperacao)
                .erro(erro)
                .coletadoEm(instante)
                .build());
    }

    @Scheduled(cron = "0 15 3 * * *")
    @Transactional
    public void limparHistoricoAntigo() {
        LocalDateTime limite = LocalDateTime.now().minusDays(Math.max(1, diasRetencao));
        leituraRepository.deleteByColetadoEmBefore(limite);
        sensorService.limparHistoricoIoTAntesDe(limite);
    }
}

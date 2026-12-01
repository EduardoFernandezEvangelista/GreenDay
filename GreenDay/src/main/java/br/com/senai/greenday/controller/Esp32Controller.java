package br.com.senai.greenday.controller;

import br.com.senai.greenday.dto.ConsultaEsp32DTO;
import br.com.senai.greenday.dto.Esp32DTO;
import br.com.senai.greenday.dto.Esp32EntradaDTO;
import br.com.senai.greenday.dto.Esp32LeituraDTO;
import br.com.senai.greenday.dto.SensorDTO;
import br.com.senai.greenday.dto.SensorGraficoDTO;
import br.com.senai.greenday.model.Usuario;
import br.com.senai.greenday.service.BombaSegurancaService;
import br.com.senai.greenday.service.Esp32MonitoramentoService;
import br.com.senai.greenday.service.Esp32Service;
import br.com.senai.greenday.service.PropriedadeService;
import br.com.senai.greenday.service.SensorService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/esp32")
@RequiredArgsConstructor
public class Esp32Controller {

    private final Esp32Service esp32Service;
    private final SensorService sensorService;
    private final PropriedadeService propriedadeService;
    private final Esp32MonitoramentoService monitoramentoService;
    private final BombaSegurancaService bombaSegurancaService;

    /** Procura ESP32 ligados na rede local (somente quem responde com o token correto). */
    @GetMapping("/descobrir")
    public ResponseEntity<List<Map<String, Object>>> descobrir(@AuthenticationPrincipal Usuario usuario) {
        if (usuario == null) return ResponseEntity.status(401).build();
        return ResponseEntity.ok(esp32Service.descobrir());
    }

    @PostMapping("/propriedades/{propriedadeId}/registrar")
    public ResponseEntity<Esp32DTO> registrar(
            @PathVariable Long propriedadeId,
            @RequestBody Esp32EntradaDTO dados,
            @AuthenticationPrincipal Usuario usuario) {

        if (usuario == null) return ResponseEntity.status(401).build();
        propriedadeService.buscarDoUsuario(propriedadeId, usuario);
        return ResponseEntity.ok(Esp32DTO.fromEntity(esp32Service.registrar(propriedadeId, dados)));
    }

    @GetMapping("/propriedades/{propriedadeId}")
    public ResponseEntity<List<Esp32DTO>> listar(
            @PathVariable Long propriedadeId,
            @AuthenticationPrincipal Usuario usuario) {

        if (usuario == null) return ResponseEntity.status(401).build();
        propriedadeService.buscarDoUsuario(propriedadeId, usuario);
        return ResponseEntity.ok(esp32Service.listarPorPropriedade(propriedadeId).stream()
                .map(Esp32DTO::fromEntity).toList());
    }

    @PutMapping("/propriedades/{propriedadeId}/dispositivos/{esp32Id}")
    public ResponseEntity<Esp32DTO> atualizar(
            @PathVariable Long propriedadeId, @PathVariable Long esp32Id,
            @RequestBody Esp32EntradaDTO dados, @AuthenticationPrincipal Usuario usuario) {
        if (usuario == null) return ResponseEntity.status(401).build();
        propriedadeService.buscarDoUsuario(propriedadeId, usuario);
        return ResponseEntity.ok(Esp32DTO.fromEntity(
                esp32Service.atualizar(propriedadeId, esp32Id, dados)));
    }

    @DeleteMapping("/propriedades/{propriedadeId}/dispositivos/{esp32Id}")
    public ResponseEntity<Void> excluir(
            @PathVariable Long propriedadeId, @PathVariable Long esp32Id,
            @AuthenticationPrincipal Usuario usuario) {
        if (usuario == null) return ResponseEntity.status(401).build();
        propriedadeService.buscarDoUsuario(propriedadeId, usuario);
        esp32Service.excluir(propriedadeId, esp32Id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/propriedades/{propriedadeId}/dispositivos/{esp32Id}/dados")
    public ResponseEntity<ConsultaEsp32DTO> consultar(
            @PathVariable Long propriedadeId, @PathVariable Long esp32Id,
            @RequestParam(defaultValue = "dados") String recurso,
            @AuthenticationPrincipal Usuario usuario) {
        if (usuario == null) return ResponseEntity.status(401).build();
        propriedadeService.buscarDoUsuario(propriedadeId, usuario);
        return ResponseEntity.ok(esp32Service.consultarSalvo(propriedadeId, esp32Id, recurso));
    }

    @PostMapping("/propriedades/{propriedadeId}/dispositivos/{esp32Id}/atualizar")
    public ResponseEntity<Map<String, Object>> atualizarLeitura(
            @PathVariable Long propriedadeId, @PathVariable Long esp32Id,
            @AuthenticationPrincipal Usuario usuario) {
        if (usuario == null) return ResponseEntity.status(401).build();
        propriedadeService.buscarDoUsuario(propriedadeId, usuario);
        return ResponseEntity.ok(monitoramentoService.coletarAgora(propriedadeId, esp32Id));
    }

    @GetMapping("/propriedades/{propriedadeId}/dispositivos/{esp32Id}/controle")
    public ResponseEntity<ConsultaEsp32DTO> estadoControle(
            @PathVariable Long propriedadeId, @PathVariable Long esp32Id,
            @AuthenticationPrincipal Usuario usuario) {
        if (usuario == null) return ResponseEntity.status(401).build();
        propriedadeService.buscarDoUsuario(propriedadeId, usuario);
        return ResponseEntity.ok(esp32Service.consultarSalvo(propriedadeId, esp32Id, "status"));
    }

    @PostMapping("/propriedades/{propriedadeId}/dispositivos/{esp32Id}/controle/modo")
    public ResponseEntity<ConsultaEsp32DTO> alterarModo(
            @PathVariable Long propriedadeId, @PathVariable Long esp32Id,
            @RequestBody Map<String, String> corpo, @AuthenticationPrincipal Usuario usuario) {
        if (usuario == null) return ResponseEntity.status(401).build();
        propriedadeService.buscarDoUsuario(propriedadeId, usuario);
        return ResponseEntity.ok(esp32Service.controlarModo(propriedadeId, esp32Id, corpo.get("modo")));
    }

    @PostMapping("/propriedades/{propriedadeId}/dispositivos/{esp32Id}/controle/bomba")
    public ResponseEntity<ConsultaEsp32DTO> acionarBomba(
            @PathVariable Long propriedadeId, @PathVariable Long esp32Id,
            @RequestBody Map<String, Object> corpo, @AuthenticationPrincipal Usuario usuario) {
        if (usuario == null) return ResponseEntity.status(401).build();
        propriedadeService.buscarDoUsuario(propriedadeId, usuario);
        boolean ligar = Boolean.TRUE.equals(corpo.get("ligar"))
                || "true".equalsIgnoreCase(String.valueOf(corpo.get("ligar")));
        return ResponseEntity.ok(bombaSegurancaService.acionar(propriedadeId, esp32Id, ligar));
    }

    @GetMapping("/propriedades/{propriedadeId}/monitoramento/ultimas")
    public ResponseEntity<List<Map<String, Object>>> ultimasLeituras(
            @PathVariable Long propriedadeId, @AuthenticationPrincipal Usuario usuario) {
        if (usuario == null) return ResponseEntity.status(401).build();
        propriedadeService.buscarDoUsuario(propriedadeId, usuario);
        return ResponseEntity.ok(monitoramentoService.ultimas(propriedadeId));
    }

    @GetMapping("/propriedades/{propriedadeId}/monitoramento/historico")
    public ResponseEntity<List<Esp32LeituraDTO>> historicoIoT(
            @PathVariable Long propriedadeId, @RequestParam(required = false) Long esp32Id,
            @AuthenticationPrincipal Usuario usuario) {
        if (usuario == null) return ResponseEntity.status(401).build();
        propriedadeService.buscarDoUsuario(propriedadeId, usuario);
        return ResponseEntity.ok(monitoramentoService.historico(propriedadeId, esp32Id));
    }

    /**
     * Histórico consolidado para o gráfico de um sensor sincronizado.
     */
    @GetMapping("/propriedades/{propriedadeId}/sensores/{sensorId}/grafico")
    public ResponseEntity<SensorGraficoDTO> grafico(
            @PathVariable Long propriedadeId,
            @PathVariable Long sensorId,
            @RequestParam(defaultValue = "24") int horas,
            @AuthenticationPrincipal Usuario usuario) {

        if (usuario == null) return ResponseEntity.status(401).build();
        propriedadeService.buscarDoUsuario(propriedadeId, usuario);
        return ResponseEntity.ok(sensorService.grafico(propriedadeId, sensorId, horas));
    }

    /** Lista os sensores que o GreenDay descobriu para a propriedade. */
    @GetMapping("/propriedades/{propriedadeId}/sensores")
    public ResponseEntity<List<SensorDTO>> sensores(
            @PathVariable Long propriedadeId,
            @AuthenticationPrincipal Usuario usuario) {

        if (usuario == null) return ResponseEntity.status(401).build();
        propriedadeService.buscarDoUsuario(propriedadeId, usuario);
        return ResponseEntity.ok(sensorService.listarPorPropriedade(propriedadeId).stream()
                .map(SensorDTO::fromEntity)
                .toList());
    }
}

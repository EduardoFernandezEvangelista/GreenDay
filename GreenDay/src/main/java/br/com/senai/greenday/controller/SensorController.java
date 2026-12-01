package br.com.senai.greenday.controller;

import br.com.senai.greenday.dto.SensorDTO;
import br.com.senai.greenday.dto.SensorTipoDTO;
import br.com.senai.greenday.model.DadosSensor;
import br.com.senai.greenday.model.Sensor;
import br.com.senai.greenday.model.Usuario;
import br.com.senai.greenday.service.PropriedadeService;
import br.com.senai.greenday.service.SensorService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Arrays;
import java.util.List;

@RestController
@RequestMapping("/api/propriedades/{propriedadeId}/sensores")
@RequiredArgsConstructor
public class SensorController {

    private final SensorService sensorService;
    private final PropriedadeService propriedadeService;

    /**
     * Retorna os tipos de sensores aceitos dentro da fazenda atual.
     *
     * O frontend usa esta lista para montar o select. Assim, o JavaScript não
     * precisa manter uma segunda cópia das unidades de medida, e o domínio
     * continua sendo a fonte oficial da relação tipo -> unidade.
     */
    @GetMapping("/tipos")
    public ResponseEntity<List<SensorTipoDTO>> listarTipos(
            @PathVariable Long propriedadeId,
            @AuthenticationPrincipal Usuario usuario) {

        if (usuario == null) {
            return ResponseEntity.status(401).build();
        }

        propriedadeService.buscarDoUsuario(propriedadeId, usuario);

        return ResponseEntity.ok(Arrays.stream(Sensor.Tipo.values())
                .map(SensorTipoDTO::fromTipo)
                .toList());
    }

    @PostMapping
    public ResponseEntity<SensorDTO> criar(
            @PathVariable Long propriedadeId,
            @RequestBody Sensor sensor,
            @AuthenticationPrincipal Usuario usuario) {

        if (usuario == null) {
            return ResponseEntity.status(401).build();
        }

        propriedadeService.buscarDoUsuario(propriedadeId, usuario);
        return ResponseEntity.ok(SensorDTO.fromEntity(sensorService.criar(propriedadeId, sensor)));
    }

    @GetMapping
    public ResponseEntity<List<SensorDTO>> listar(
            @PathVariable Long propriedadeId,
            @AuthenticationPrincipal Usuario usuario) {

        if (usuario == null) {
            return ResponseEntity.status(401).build();
        }

        propriedadeService.buscarDoUsuario(propriedadeId, usuario);
        List<SensorDTO> sensores = sensorService.listarPorPropriedade(propriedadeId).stream()
                .map(SensorDTO::fromEntity)
                .toList();
        return ResponseEntity.ok(sensores);
    }

    @GetMapping("/{id}/historico")
    public ResponseEntity<List<DadosSensor>> historico(
            @PathVariable Long propriedadeId,
            @PathVariable Long id,
            @AuthenticationPrincipal Usuario usuario) {

        if (usuario == null) {
            return ResponseEntity.status(401).build();
        }

        propriedadeService.buscarDoUsuario(propriedadeId, usuario);
        return ResponseEntity.ok(sensorService.historico(propriedadeId, id));
    }

    @PutMapping("/{id}")
    public ResponseEntity<SensorDTO> atualizar(
            @PathVariable Long propriedadeId,
            @PathVariable Long id,
            @RequestBody Sensor dados,
            @AuthenticationPrincipal Usuario usuario) {

        if (usuario == null) {
            return ResponseEntity.status(401).build();
        }

        propriedadeService.buscarDoUsuario(propriedadeId, usuario);
        return ResponseEntity.ok(SensorDTO.fromEntity(sensorService.atualizar(propriedadeId, id, dados)));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> excluir(
            @PathVariable Long propriedadeId,
            @PathVariable Long id,
            @AuthenticationPrincipal Usuario usuario) {

        if (usuario == null) {
            return ResponseEntity.status(401).build();
        }

        propriedadeService.buscarDoUsuario(propriedadeId, usuario);
        sensorService.excluir(propriedadeId, id);
        return ResponseEntity.noContent().build();
    }
}

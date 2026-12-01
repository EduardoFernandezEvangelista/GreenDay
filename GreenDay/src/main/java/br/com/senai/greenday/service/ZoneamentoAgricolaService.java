package br.com.senai.greenday.service;

import br.com.senai.greenday.model.ZoneamentoAgricola;
import br.com.senai.greenday.repository.ZoneamentoAgricolaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class ZoneamentoAgricolaService {

    private final ZoneamentoAgricolaRepository repository;

    public List<ZoneamentoAgricola> listarPorUf(String uf) {
        if (uf == null || uf.isBlank()) {
            return List.of();
        }
        return repository.findByUfOrderByCulturaNomeAsc(uf.trim().toUpperCase());
    }

    public Optional<ZoneamentoAgricola> buscar(String uf, String culturaCodigo) {
        if (uf == null || uf.isBlank() || culturaCodigo == null || culturaCodigo.isBlank()) {
            return Optional.empty();
        }
        return repository.findByUfAndCulturaCodigo(uf.trim().toUpperCase(), culturaCodigo.trim().toUpperCase());
    }

    public ZoneamentoAgricola salvar(ZoneamentoAgricola zoneamento) {
        return repository.save(zoneamento);
    }
}

package br.com.senai.greenday.service;

import br.com.senai.greenday.model.RegiaoAgricola;
import br.com.senai.greenday.repository.RegiaoAgricolaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class RegiaoAgricolaService {

    private final RegiaoAgricolaRepository repository;

    public List<RegiaoAgricola> listar() {
        return repository.findAllByOrderByUfAsc();
    }

    public Optional<RegiaoAgricola> buscarPorUf(String uf) {
        if (uf == null || uf.isBlank()) {
            return Optional.empty();
        }
        return repository.findByUf(uf.trim().toUpperCase());
    }

    public RegiaoAgricola salvar(RegiaoAgricola regiao) {
        return repository.save(regiao);
    }
}

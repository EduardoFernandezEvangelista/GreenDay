package br.com.senai.greenday.service;

import br.com.senai.greenday.model.Praga;
import br.com.senai.greenday.repository.PragaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class PragaService {

    private final PragaRepository repository;

    public List<Praga> listar() {
        return repository.findAllByOrderByNomeAsc();
    }

    public List<Praga> listarPorCulturas(Collection<String> codigosCulturas) {
        if (codigosCulturas == null || codigosCulturas.isEmpty()) {
            return List.of();
        }
        return repository.findByCulturas(codigosCulturas);
    }

    public Optional<Praga> buscarPorCodigo(String codigo) {
        return repository.findByCodigo(codigo);
    }

    public Praga salvar(Praga praga) {
        return repository.save(praga);
    }
}

package br.com.senai.greenday.repository;

import br.com.senai.greenday.model.HistoricoIa;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface HistoricoIaRepository extends JpaRepository<HistoricoIa, Long> {

    List<HistoricoIa> findTop12ByUsuarioIdOrderByCriadoEmDesc(Long usuarioId);

    Optional<HistoricoIa> findByIdAndUsuarioId(Long id, Long usuarioId);
}

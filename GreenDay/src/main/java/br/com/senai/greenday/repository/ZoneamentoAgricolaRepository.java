package br.com.senai.greenday.repository;

import br.com.senai.greenday.model.ZoneamentoAgricola;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ZoneamentoAgricolaRepository extends JpaRepository<ZoneamentoAgricola, Long> {

    List<ZoneamentoAgricola> findByUfOrderByCulturaNomeAsc(String uf);

    Optional<ZoneamentoAgricola> findByUfAndCulturaCodigo(String uf, String culturaCodigo);
}

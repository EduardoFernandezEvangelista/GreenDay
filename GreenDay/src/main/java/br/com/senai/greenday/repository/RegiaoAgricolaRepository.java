package br.com.senai.greenday.repository;

import br.com.senai.greenday.model.RegiaoAgricola;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface RegiaoAgricolaRepository extends JpaRepository<RegiaoAgricola, Long> {

    Optional<RegiaoAgricola> findByUf(String uf);

    List<RegiaoAgricola> findAllByOrderByUfAsc();
}

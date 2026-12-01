package br.com.senai.greenday.repository;

import br.com.senai.greenday.model.Praga;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface PragaRepository extends JpaRepository<Praga, Long> {

    Optional<Praga> findByCodigo(String codigo);

    List<Praga> findAllByOrderByNomeAsc();

    @Query("select distinct p from Praga p join p.culturasAfetadas c where c in :codigos order by p.nome asc")
    List<Praga> findByCulturas(@Param("codigos") Collection<String> codigos);
}

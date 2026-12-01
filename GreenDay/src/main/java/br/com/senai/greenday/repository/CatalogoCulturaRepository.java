package br.com.senai.greenday.repository;

import br.com.senai.greenday.model.CatalogoCultura;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

/**
 * Fornece consultas JPA para o catálogo técnico e regional de culturas.
 */
public interface CatalogoCulturaRepository extends JpaRepository<CatalogoCultura, Long> {
    List<CatalogoCultura> findAllByOrderByNomeAsc();

    Optional<CatalogoCultura> findByCodigo(String codigo);

    @Query("select distinct c from CatalogoCultura c join c.estadosRecomendados estado where estado = :uf order by c.nome asc")
    List<CatalogoCultura> findRecomendadasPorUf(@Param("uf") String uf);
}

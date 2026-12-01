package br.com.senai.greenday.repository;

import br.com.senai.greenday.model.Cultura;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface CulturaRepository extends JpaRepository<Cultura, Long> {
    List<Cultura> findByPropriedadeId(Long propriedadeId);

    @Query("select c from Cultura c join fetch c.propriedade")
    List<Cultura> findAllComPropriedade();

    /** Busca a cultura somente dentro da propriedade informada. */
    Optional<Cultura> findByIdAndPropriedadeId(Long id, Long propriedadeId);

    /**
     * Soma a área ocupada pelas demais culturas da propriedade. O ID da
     * cultura em edição é excluído para que a própria área atual não seja
     * contada duas vezes durante uma atualização.
     */
    @Query("""
            select coalesce(sum(c.areaOcupadaHectares), 0)
            from Cultura c
            where c.propriedade.id = :propriedadeId
              and (:culturaId is null or c.id <> :culturaId)
            """)
    Double somarAreaOcupada(
            @Param("propriedadeId") Long propriedadeId,
            @Param("culturaId") Long culturaId
    );
}

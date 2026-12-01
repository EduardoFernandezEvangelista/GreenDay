package br.com.senai.greenday.repository;

import br.com.senai.greenday.model.Propriedade;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

/**
 * Fornece consultas JPA para recuperar propriedades pertencentes ao usuário.
 */
public interface PropriedadeRepository extends JpaRepository<Propriedade, Long> {
    List<Propriedade> findByProprietarioId(Long usuarioId);

    @Query("select p.id from Propriedade p")
    List<Long> findAllIds();
}

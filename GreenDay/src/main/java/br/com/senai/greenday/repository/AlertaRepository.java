package br.com.senai.greenday.repository;

import br.com.senai.greenday.model.Alerta;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AlertaRepository extends JpaRepository<Alerta, Long> {
    List<Alerta> findByPropriedadeIdOrderByCriadoEmDesc(Long propriedadeId);
    List<Alerta> findByPropriedadeIdAndLidoFalse(Long propriedadeId);

    boolean existsByPropriedadeIdAndTipoAndLidoFalse(Long propriedadeId, Alerta.Tipo tipo);

    /** Busca o alerta somente se ele pertencer à propriedade informada. */
    Optional<Alerta> findByIdAndPropriedadeId(Long id, Long propriedadeId);
}

package br.com.senai.greenday.repository;

import br.com.senai.greenday.model.Esp32;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface Esp32Repository extends JpaRepository<Esp32, Long> {
    List<Esp32> findByPropriedadeId(Long propriedadeId);

    Optional<Esp32> findByCodigoDispositivo(String codigoDispositivo);

    List<Esp32> findByEnderecoIp(String enderecoIp);

    /** Busca um dispositivo somente dentro da propriedade informada. */
    Optional<Esp32> findByIdAndPropriedadeId(Long id, Long propriedadeId);

    @Query("select e from Esp32 e join fetch e.propriedade")
    List<Esp32> findAllComPropriedade();

    @Query("select e from Esp32 e join fetch e.propriedade where e.id = :id and e.propriedade.id = :propriedadeId")
    Optional<Esp32> findByIdAndPropriedadeIdComPropriedade(@Param("id") Long id, @Param("propriedadeId") Long propriedadeId);
}

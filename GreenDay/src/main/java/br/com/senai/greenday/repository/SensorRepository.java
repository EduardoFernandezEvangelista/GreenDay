package br.com.senai.greenday.repository;

import br.com.senai.greenday.model.Sensor;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;

import java.util.List;
import java.util.Optional;

public interface SensorRepository extends JpaRepository<Sensor, Long> {
    @EntityGraph(attributePaths = "esp32")
    List<Sensor> findByPropriedadeId(Long propriedadeId);

    @EntityGraph(attributePaths = "esp32")
    List<Sensor> findByEsp32Id(Long esp32Id);

    @EntityGraph(attributePaths = "esp32")
    Optional<Sensor> findFirstByEsp32IdAndTipo(Long esp32Id, Sensor.Tipo tipo);


    /** Busca o sensor garantindo que ele pertence à propriedade informada. */
    Optional<Sensor> findByIdAndPropriedadeId(Long id, Long propriedadeId);
}

package br.com.senai.greenday.repository;

import br.com.senai.greenday.model.Esp32Leitura;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface Esp32LeituraRepository extends JpaRepository<Esp32Leitura, Long> {
    Optional<Esp32Leitura> findFirstByEsp32IdOrderByColetadoEmDesc(Long esp32Id);

    Optional<Esp32Leitura> findFirstByEsp32IdAndOnlineTrueOrderByColetadoEmDesc(Long esp32Id);
    @EntityGraph(attributePaths = "esp32")
    List<Esp32Leitura> findTop500ByEsp32IdOrderByColetadoEmDesc(Long esp32Id);
    long deleteByColetadoEmBefore(LocalDateTime limite);
}

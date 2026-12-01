package br.com.senai.greenday.repository;

import br.com.senai.greenday.model.Irrigacao;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface IrrigacaoRepository extends JpaRepository<Irrigacao, Long> {
    List<Irrigacao> findByPropriedadeIdOrderByProgramadaParaDesc(Long propriedadeId);
    List<Irrigacao> findByStatus(Irrigacao.Status status);
    List<Irrigacao> findByStatusAndPropriedadeId(Irrigacao.Status status, Long propriedadeId);

    @Query("select i from Irrigacao i join fetch i.propriedade where i.status = :status")
    List<Irrigacao> findByStatusComPropriedade(@Param("status") Irrigacao.Status status);

    boolean existsByCulturaIdAndStatusInAndProgramadaParaAfter(
            Long culturaId, List<Irrigacao.Status> statuses, LocalDateTime limite);

    boolean existsByCulturaIdAndStatusAndInicioAfter(
            Long culturaId, Irrigacao.Status status, LocalDateTime limite);

    /** Busca a irrigação dentro do contexto da propriedade. */
    Optional<Irrigacao> findByIdAndPropriedadeId(Long id, Long propriedadeId);
}

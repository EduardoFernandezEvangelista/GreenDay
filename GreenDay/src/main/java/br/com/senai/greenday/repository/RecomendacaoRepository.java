package br.com.senai.greenday.repository;

import br.com.senai.greenday.model.Recomendacao;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface RecomendacaoRepository extends JpaRepository<Recomendacao, Long> {
    List<Recomendacao> findByPropriedadeIdOrderByGeradaEmDesc(Long propriedadeId);

    void deleteByPropriedadeIdAndCategoria(Long propriedadeId, String categoria);
}

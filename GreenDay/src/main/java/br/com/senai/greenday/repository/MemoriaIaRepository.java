package br.com.senai.greenday.repository;

import br.com.senai.greenday.model.MemoriaIa;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface MemoriaIaRepository extends JpaRepository<MemoriaIa, Long> {

    List<MemoriaIa> findByUsuarioIdAndAtivoTrueOrderByReforcosDescAtualizadoEmDesc(Long usuarioId);

    List<MemoriaIa> findByUsuarioIdOrderByAtualizadoEmDesc(Long usuarioId);
}

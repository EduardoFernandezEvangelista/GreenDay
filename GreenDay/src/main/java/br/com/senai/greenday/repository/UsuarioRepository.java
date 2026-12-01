package br.com.senai.greenday.repository;

import br.com.senai.greenday.model.Usuario;
import br.com.senai.greenday.model.Role;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/**
 * Fornece consultas JPA para localizar e validar usuários.
 */
public interface UsuarioRepository extends JpaRepository<Usuario, Long> {
    Optional<Usuario> findByEmail(String email);
    Optional<Usuario> findByEmailIgnoreCase(String email);
    Optional<Usuario> findByTelefone(String telefone);
    boolean existsByEmail(String email);

    /** Conta contas ativas de uma determinada função para preservar a administração do sistema. */
    long countByRole(Role role);

    long countByRoleAndAtivoTrue(Role role);
}

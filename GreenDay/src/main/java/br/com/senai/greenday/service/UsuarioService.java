package br.com.senai.greenday.service;

import br.com.senai.greenday.dto.CadastroDTO;
import br.com.senai.greenday.exception.ResourceNotFoundException;
import br.com.senai.greenday.model.Role;
import br.com.senai.greenday.model.Usuario;
import br.com.senai.greenday.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
/**
 * Centraliza regras de negócio relacionadas a criação, atualização, ativação e exclusão de usuários.
 */
public class UsuarioService {

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;

    public Usuario cadastrar(CadastroDTO dto) {
        if (usuarioRepository.existsByEmail(dto.getEmail())) {
            throw new IllegalArgumentException("Ja existe um usuario com esse email");
        }

        Usuario usuario = Usuario.builder()
                .nome(dto.getNome())
                .email(dto.getEmail())
                .senha(passwordEncoder.encode(dto.getSenha()))
                .telefone(dto.getTelefone())
                .role(Role.PRODUTOR)
                .build();

        return usuarioRepository.save(usuario);
    }

    public List<Usuario> listarTodos() {
        return usuarioRepository.findAll();
    }

    public Usuario buscarPorId(Long id) {
        return usuarioRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario nao encontrado: " + id));
    }

    public Usuario buscarPorEmail(String email) {
        return usuarioRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario nao encontrado: " + email));
    }

    public Usuario atualizar(Long id, CadastroDTO dto) {
        Usuario usuario = buscarPorId(id);
        usuario.setNome(dto.getNome());
        usuario.setTelefone(dto.getTelefone());
        if (dto.getSenha() != null && !dto.getSenha().isBlank()) {
            usuario.setSenha(passwordEncoder.encode(dto.getSenha()));
        }
        return usuarioRepository.save(usuario);
    }

    @Transactional
    public Usuario atualizarAdmin(Long id, String nome, String telefone, Role role, Usuario operador) {
        Usuario usuario = buscarPorId(id);

        if (nome == null || nome.isBlank()) {
            throw new IllegalArgumentException("O nome do usuário é obrigatório.");
        }
        if (role == null) {
            throw new IllegalArgumentException("O perfil do usuário é obrigatório.");
        }

        // Evita que o administrador altere o próprio perfil pela tela administrativa.
        // Isso também impede que a sessão continue aparentando privilégios antigos.
        if (operador != null && operador.getId() != null && operador.getId().equals(usuario.getId())
                && role != usuario.getRole()) {
            throw new IllegalArgumentException("Você não pode alterar o próprio perfil de acesso.");
        }

        // Nunca permita remover o último administrador cadastrado; isso poderia bloquear a gestão do sistema.
        if (usuario.getRole() == Role.ADMIN && role != Role.ADMIN
                && usuarioRepository.countByRole(Role.ADMIN) <= 1) {
            throw new IllegalArgumentException("Não é possível rebaixar o último administrador cadastrado.");
        }

        usuario.setNome(nome.trim());
        usuario.setTelefone(telefone != null && !telefone.isBlank() ? telefone.trim() : null);
        usuario.setRole(role);

        return usuarioRepository.save(usuario);
    }

    /** Desativa uma conta, preservando pelo menos um administrador ativo. */
    @Transactional
    public void desativar(Long id, Usuario operador) {
        Usuario usuario = buscarPorId(id);

        if (operador != null && operador.getId() != null && operador.getId().equals(usuario.getId())) {
            throw new IllegalArgumentException("Você não pode desativar a própria conta por esta tela.");
        }

        if (usuario.getRole() == Role.ADMIN && usuario.isAtivo()
                && usuarioRepository.countByRoleAndAtivoTrue(Role.ADMIN) <= 1) {
            throw new IllegalArgumentException("Não é possível desativar o último administrador ativo.");
        }

        usuario.setAtivo(false);
        usuarioRepository.save(usuario);
    }

    /** Reativa uma conta previamente desativada. O controller restringe essa operação a ADMIN. */
    @Transactional
    public void ativar(Long id) {
        Usuario usuario = buscarPorId(id);
        usuario.setAtivo(true);
        usuarioRepository.save(usuario);
    }

    /**
     * Exclui permanentemente um usuário e todos os dados pertencentes ao seu
     * agregado. A operação é transacional: ou toda a árvore de dados é removida,
     * ou a transação falha e o banco não fica parcialmente alterado.
     *
     * A regra de segurança impede que o administrador exclua a própria conta
     * por esta tela, evitando que uma operação administrativa remova a última
     * credencial de acesso ao sistema.
     */
    @Transactional
    public void excluirPermanentemente(Long id, Usuario administrador) {
        Usuario alvo = buscarPorId(id);

        if (administrador != null && administrador.getId() != null
                && administrador.getId().equals(alvo.getId())) {
            throw new IllegalArgumentException("O administrador não pode excluir a própria conta por esta operação.");
        }

        if (alvo.getRole() == Role.ADMIN && usuarioRepository.countByRole(Role.ADMIN) <= 1) {
            throw new IllegalArgumentException("Não é possível excluir o último administrador cadastrado.");
        }

        usuarioRepository.delete(alvo);
        usuarioRepository.flush();
    }
}

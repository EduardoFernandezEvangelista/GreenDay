package br.com.senai.greenday;

import br.com.senai.greenday.dto.CadastroDTO;
import br.com.senai.greenday.model.Role;
import br.com.senai.greenday.model.Usuario;
import br.com.senai.greenday.repository.UsuarioRepository;
import br.com.senai.greenday.service.UsuarioService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UsuarioServiceTest {

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private UsuarioService usuarioService;

    private CadastroDTO cadastroDTO;

    @BeforeEach
    void setUp() {
        cadastroDTO = new CadastroDTO("Maria Silva", "maria@greenday.com", "senha123", "11999999999");
    }

    @Test
    void deveCadastrarNovoUsuarioComSucesso() {
        when(usuarioRepository.existsByEmail(cadastroDTO.getEmail())).thenReturn(false);
        when(passwordEncoder.encode(cadastroDTO.getSenha())).thenReturn("senha-criptografada");
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(inv -> inv.getArgument(0));

        Usuario resultado = usuarioService.cadastrar(cadastroDTO);

        assertEquals("Maria Silva", resultado.getNome());
        assertEquals(Role.PRODUTOR, resultado.getRole());
        assertEquals("senha-criptografada", resultado.getSenha());
        verify(usuarioRepository).save(any(Usuario.class));
    }

    @Test
    void naoDeveCadastrarUsuarioComEmailDuplicado() {
        when(usuarioRepository.existsByEmail(cadastroDTO.getEmail())).thenReturn(true);

        assertThrows(IllegalArgumentException.class, () -> usuarioService.cadastrar(cadastroDTO));
        verify(usuarioRepository, never()).save(any());
    }

    @Test
    void deveBuscarUsuarioPorEmail() {
        Usuario usuario = Usuario.builder().id(1L).email("maria@greenday.com").build();
        when(usuarioRepository.findByEmail("maria@greenday.com")).thenReturn(Optional.of(usuario));

        Usuario resultado = usuarioService.buscarPorEmail("maria@greenday.com");

        assertEquals(1L, resultado.getId());
    }
    @Test
    void naoDevePermitirRebaixarUltimoAdministradorAtivo() {
        Usuario alvo = Usuario.builder()
                .id(2L)
                .nome("Admin")
                .email("admin@greenday.com")
                .role(Role.ADMIN)
                .ativo(true)
                .build();
        Usuario operador = Usuario.builder()
                .id(1L)
                .email("outro-admin@greenday.com")
                .role(Role.ADMIN)
                .ativo(true)
                .build();

        when(usuarioRepository.findById(2L)).thenReturn(Optional.of(alvo));
        when(usuarioRepository.countByRole(Role.ADMIN)).thenReturn(1L);

        assertThrows(IllegalArgumentException.class,
                () -> usuarioService.atualizarAdmin(2L, "Admin", null, Role.PRODUTOR, operador));
        verify(usuarioRepository, never()).save(alvo);
    }

    @Test
    void naoDevePermitirDesativarUltimoAdministradorAtivo() {
        Usuario alvo = Usuario.builder()
                .id(2L)
                .nome("Admin")
                .email("admin@greenday.com")
                .role(Role.ADMIN)
                .ativo(true)
                .build();
        Usuario operador = Usuario.builder()
                .id(1L)
                .email("outro-admin@greenday.com")
                .role(Role.ADMIN)
                .ativo(true)
                .build();

        when(usuarioRepository.findById(2L)).thenReturn(Optional.of(alvo));
        when(usuarioRepository.countByRoleAndAtivoTrue(Role.ADMIN)).thenReturn(1L);

        assertThrows(IllegalArgumentException.class,
                () -> usuarioService.desativar(2L, operador));
        verify(usuarioRepository, never()).save(alvo);
    }

    @Test
    void cadastroPublicoSempreCriaUsuarioNormal() {
        when(usuarioRepository.existsByEmail(cadastroDTO.getEmail())).thenReturn(false);
        when(passwordEncoder.encode(cadastroDTO.getSenha())).thenReturn("senha-criptografada");
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(inv -> inv.getArgument(0));

        Usuario resultado = usuarioService.cadastrar(cadastroDTO);

        assertEquals(Role.PRODUTOR, resultado.getRole());
    }

    @Test
    void deveExcluirUsuarioPermanentemente() {
        Usuario alvo = Usuario.builder().id(2L).email("alvo@greenday.com").build();
        Usuario admin = Usuario.builder().id(1L).email("admin@greenday.com").role(Role.ADMIN).build();
        when(usuarioRepository.findById(2L)).thenReturn(Optional.of(alvo));

        usuarioService.excluirPermanentemente(2L, admin);

        verify(usuarioRepository).delete(alvo);
        verify(usuarioRepository).flush();
    }

    @Test
    void naoDevePermitirQueAdministradorExcluaPropriaConta() {
        Usuario admin = Usuario.builder().id(1L).email("admin@greenday.com").role(Role.ADMIN).build();
        when(usuarioRepository.findById(1L)).thenReturn(Optional.of(admin));

        assertThrows(IllegalArgumentException.class,
                () -> usuarioService.excluirPermanentemente(1L, admin));
        verify(usuarioRepository, never()).delete(any());
    }

}

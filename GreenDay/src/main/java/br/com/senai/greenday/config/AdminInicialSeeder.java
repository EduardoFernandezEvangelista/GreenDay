package br.com.senai.greenday.config;

import br.com.senai.greenday.model.Role;
import br.com.senai.greenday.model.Usuario;
import br.com.senai.greenday.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.Locale;

/**
 * Cria ou promove a primeira conta administrativa de forma controlada.
 *
 * <p>O bootstrap fica desativado quando GREENDAY_ADMIN_EMAIL não está
 * configurado. Ele só age quando não existe nenhum usuário com a role ADMIN,
 * para não promover novamente uma conta que um administrador tenha rebaixado
 * intencionalmente em uma inicialização futura.</p>
 *
 * <p>Se o e-mail informado já pertence a uma conta, essa conta é promovida e
 * ativada, sem alterar sua senha atual. Se ainda não existir, é criada uma
 * conta nova usando uma senha definida pelo ambiente e armazenada com BCrypt.</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AdminInicialSeeder implements CommandLineRunner {

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${greenday.admin.initial-email:}")
    private String emailConfigurado;

    @Value("${greenday.admin.initial-password:}")
    private String senhaInicial;

    @Value("${greenday.admin.initial-name:Administrador GreenDay}")
    private String nomeInicial;

    @Override
    public void run(String... args) {
        boolean emailInformado = StringUtils.hasText(emailConfigurado);
        boolean senhaInformada = StringUtils.hasText(senhaInicial);

        // Não há configuração de bootstrap: a inicialização normal continua sem alterações.
        if (!emailInformado && !senhaInformada) {
            log.debug("Bootstrap do primeiro administrador não configurado.");
            return;
        }

        if (!emailInformado) {
            throw new IllegalStateException(
                    "Configure GREENDAY_ADMIN_EMAIL antes de inicializar a conta administrativa.");
        }

        String email = emailConfigurado.trim().toLowerCase(Locale.ROOT);

        // Se já existe um administrador, não alteramos contas automaticamente a cada startup.
        if (usuarioRepository.countByRole(Role.ADMIN) > 0) {
            log.info("Já existe um administrador. Bootstrap inicial ignorado.");
            return;
        }

        // Permite promover uma conta já cadastrada sem criar uma segunda conta nem trocar a senha.
        var contaExistente = usuarioRepository.findByEmailIgnoreCase(email);
        if (contaExistente.isPresent()) {
            Usuario usuario = contaExistente.get();
            usuario.setRole(Role.ADMIN);
            usuario.setAtivo(true);
            usuarioRepository.save(usuario);
            log.info("A conta existente foi promovida para ADMIN. A senha atual foi preservada.");
            return;
        }

        if (!senhaInformada) {
            throw new IllegalStateException(
                    "A conta informada ainda não existe. Configure GREENDAY_ADMIN_PASSWORD " +
                    "com uma senha forte de pelo menos 12 caracteres para criá-la.");
        }

        if (senhaInicial.length() < 12) {
            throw new IllegalStateException(
                    "GREENDAY_ADMIN_PASSWORD deve ter pelo menos 12 caracteres.");
        }

        if (!StringUtils.hasText(nomeInicial)) {
            throw new IllegalStateException("GREENDAY_ADMIN_NAME não pode ficar vazio.");
        }

        Usuario administrador = Usuario.builder()
                .nome(nomeInicial.trim())
                .email(email)
                .senha(passwordEncoder.encode(senhaInicial))
                .role(Role.ADMIN)
                .ativo(true)
                .build();

        usuarioRepository.save(administrador);
        log.info("Primeira conta ADMIN criada. E-mail: {}. A senha não é registrada nos logs.", email);
    }
}

package br.com.senai.greenday.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.lang.NonNull;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

@Component
@RequiredArgsConstructor
public class JwtFilter extends OncePerRequestFilter {

    private final JwtService jwtService;
    private final UserDetailsServiceImpl userDetailsService;

    @Override
    protected void doFilterInternal(
            @NonNull HttpServletRequest request,
            @NonNull HttpServletResponse response,
            @NonNull FilterChain filterChain)
            throws ServletException, IOException {

        String token = null;

        // 1) Procura o JWT no header Authorization: Bearer <token>
        // (usado por todas as paginas que autenticam via fetch/localStorage)
        String authHeader = request.getHeader("Authorization");

        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            token = authHeader.substring(7);
        }

        // 2) Se nao veio no header, tenta o cookie JWT
        // (usado pelo formulario de login server-side)
        if (token == null || token.isEmpty()) {

            Cookie[] cookies = request.getCookies();

            if (cookies != null) {

                for (Cookie cookie : cookies) {

                    if ("JWT".equals(cookie.getName())) {
                        token = cookie.getValue();
                        break;
                    }
                }
            }
        }

        // Se não encontrou token, continua normalmente
        if (token == null || token.isEmpty()) {
            filterChain.doFilter(request, response);
            return;
        }

        try {

            String email = jwtService.extrairEmail(token);

            if (email != null) {
                // Sempre recarrega as permissões do banco ao usar JWT. Isso garante que
                // uma alteração de role feita pelo ADMIN passe a valer sem confiar em
                // autoridades antigas que possam ter ficado guardadas na sessão.
                UserDetails userDetails = userDetailsService.loadUserByUsername(email);

                if (jwtService.tokenValido(token, userDetails) && userDetails.isEnabled()) {
                    UsernamePasswordAuthenticationToken authToken =
                            new UsernamePasswordAuthenticationToken(
                                    userDetails,
                                    null,
                                    userDetails.getAuthorities()
                            );

                    authToken.setDetails(
                            new WebAuthenticationDetailsSource().buildDetails(request)
                    );

                    SecurityContextHolder.getContext().setAuthentication(authToken);
                } else {
                    // A conta foi desativada ou o token não é mais válido.
                    // Não permitimos que a autenticação de sessão mantenha acesso residual.
                    SecurityContextHolder.clearContext();
                }
            }

        } catch (Exception e) {

            // Token inválido ou expirado.
            // Continua sem autenticar o usuário.
            SecurityContextHolder.clearContext();
        }

        filterChain.doFilter(request, response);
    }
}
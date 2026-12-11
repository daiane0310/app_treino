package com.apptreino.security;

import com.apptreino.model.StatusConta;
import com.apptreino.repository.UsuarioRepository;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtService jwtService;

    private final UsuarioRepository usuarios;

    public JwtAuthenticationFilter(JwtService jwtService, UsuarioRepository usuarios) {
        this.jwtService = jwtService;
        this.usuarios = usuarios;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        String authorization = request.getHeader("Authorization");

        if (authorization == null || !authorization.startsWith(BEARER_PREFIX)) {
            filterChain.doFilter(request, response);
            return;
        }

        String token = authorization.substring(BEARER_PREFIX.length());

        try {
            Claims claims = jwtService.validarEExtrairClaims(token);

            if (SecurityContextHolder.getContext().getAuthentication() == null) {
                Long usuarioId = claims.get("id", Long.class);
                Long versao = claims.get("versaoSessao", Long.class);
                if (usuarioId == null) {
                    throw new IllegalArgumentException("Identificador de sessão ausente");
                }
                var usuario = usuarios.findById(usuarioId)
                        .filter(conta -> conta.getStatus() == StatusConta.ATIVA)
                        .filter(conta -> conta.getVersaoSessao() == (versao == null ? 0 : versao))
                        .orElseThrow(() -> new IllegalArgumentException("Sessão revogada"));
                var authority = new SimpleGrantedAuthority("ROLE_" + usuario.getTipo().name());
                var authentication = new UsernamePasswordAuthenticationToken(usuario.getEmail(), null, List.of(authority));
                authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                SecurityContextHolder.getContext().setAuthentication(authentication);
            }
        } catch (JwtException | IllegalArgumentException ignored) {
            // Token inválido ou expirado: a requisição continua sem autenticação.
        }

        filterChain.doFilter(request, response);
    }
}

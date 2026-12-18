package org.example.queuecarebackend.identity.security;

import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.example.queuecarebackend.identity.entity.Account;
import org.example.queuecarebackend.identity.repository.AccountRepository;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.UUID;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {
    private final JwtService jwtService;
    private final AccountRepository accountRepository;
    private final SessionRevocationService sessionRevocationService;

    public JwtAuthenticationFilter(
            JwtService jwtService,
            AccountRepository accountRepository,
            SessionRevocationService sessionRevocationService
    ) {
        this.jwtService = jwtService;
        this.accountRepository = accountRepository;
        this.sessionRevocationService = sessionRevocationService;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String authorization = request.getHeader("Authorization");
        if (authorization != null && authorization.startsWith("Bearer ")) {
            String token = authorization.substring(7);
            try {
                var claims = jwtService.parseClaims(token);
                UUID accountId = UUID.fromString(claims.getSubject());
                Object claimValue = claims.get("sessionVersion");
                long tokenSessionVersion = claimValue == null
                        ? 0L
                        : claimValue instanceof Number number ? number.longValue() : -1L;
                Account account = accountRepository.findById(accountId).orElse(null);
                if (account == null || tokenSessionVersion < 0
                        || !sessionRevocationService.isTokenCurrent(account, tokenSessionVersion)) {
                    SecurityContextHolder.clearContext();
                } else if (SecurityContextHolder.getContext().getAuthentication() == null) {
                    AccountPrincipal principal = new AccountPrincipal(account);
                    if (principal.isEnabled()) {
                        UsernamePasswordAuthenticationToken authentication =
                                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());
                        authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                        SecurityContextHolder.getContext().setAuthentication(authentication);
                    }
                }
            } catch (JwtException | IllegalArgumentException ignored) {
                SecurityContextHolder.clearContext();
            }
        }
        filterChain.doFilter(request, response);
    }
}

package com.moviewebsite.api.auth.security;

import com.moviewebsite.api.user.domain.UserAuthState;
import com.moviewebsite.api.user.domain.UserStatus;
import com.moviewebsite.api.user.repository.UserRepository;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import java.util.Optional;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Authenticates requests from the HttpOnly {@code access_token} cookie, then applies the user's
 * <em>stored</em> status and role (FR-021, SPEC-006 §2.1). A suspended or deleted user is treated
 * as anonymous, and the token's role claim is never used for authorization. The lookup is not
 * cached on purpose: suspension must take effect on the next request (PD-019).
 */
@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtService jwtService;
    private final UserRepository userRepository;

    public JwtAuthenticationFilter(JwtService jwtService, UserRepository userRepository) {
        this.jwtService = jwtService;
        this.userRepository = userRepository;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain)
            throws ServletException, IOException {
        String token = extractCookie(request, AuthCookieService.ACCESS_COOKIE_NAME);
        if (token != null && !token.isBlank()) {
            try {
                AuthenticatedUser claims = jwtService.parseAccessToken(token);
                Optional<UserAuthState> stored = userRepository.findAuthStateById(claims.userId());
                if (stored.isPresent() && stored.get().getStatus() == UserStatus.ACTIVE) {
                    AuthenticatedUser principal =
                            new AuthenticatedUser(claims.userId(), stored.get().getRole());
                    var authority = new SimpleGrantedAuthority("ROLE_" + principal.role().name());
                    var authentication = new UsernamePasswordAuthenticationToken(
                            principal, null, List.of(authority));
                    SecurityContextHolder.getContext().setAuthentication(authentication);
                } else {
                    SecurityContextHolder.clearContext();
                }
            } catch (JwtException ex) {
                SecurityContextHolder.clearContext();
            }
        }
        filterChain.doFilter(request, response);
    }

    private String extractCookie(HttpServletRequest request, String name) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) return null;
        for (Cookie cookie : cookies) {
            if (name.equals(cookie.getName())) {
                return cookie.getValue();
            }
        }
        return null;
    }
}

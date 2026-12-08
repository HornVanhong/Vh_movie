package com.moviewebsite.api.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.moviewebsite.api.auth.security.AuthCookieService;
import com.moviewebsite.api.auth.security.AuthenticatedUser;
import com.moviewebsite.api.auth.security.JwtAuthenticationFilter;
import com.moviewebsite.api.auth.security.JwtService;
import com.moviewebsite.api.user.domain.UserAuthState;
import com.moviewebsite.api.user.domain.UserRole;
import com.moviewebsite.api.user.domain.UserStatus;
import com.moviewebsite.api.user.repository.UserRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.http.Cookie;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

/** TC-080 (FR-021): the filter authorizes with the stored status and role, never the token claim. */
class JwtAuthenticationFilterTest {

    private final JwtService jwtService = mock(JwtService.class);
    private final UserRepository userRepository = mock(UserRepository.class);
    private final FilterChain chain = mock(FilterChain.class);
    private final JwtAuthenticationFilter filter = new JwtAuthenticationFilter(jwtService, userRepository);
    private final UUID userId = UUID.randomUUID();

    @BeforeEach
    void tokenClaimsUserRole() {
        SecurityContextHolder.clearContext();
        // The token still says USER; only the stored state may grant ADMIN.
        when(jwtService.parseAccessToken("valid")).thenReturn(new AuthenticatedUser(userId, UserRole.USER));
    }

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void activeUserIsAuthenticatedWithStoredRole_TC080() throws Exception {
        when(userRepository.findAuthStateById(userId)).thenReturn(Optional.of(state(UserRole.ADMIN, UserStatus.ACTIVE)));

        MockHttpServletRequest request = requestWithToken();
        filter.doFilter(request, new MockHttpServletResponse(), chain);

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        assertThat(auth).isNotNull();
        assertThat(((AuthenticatedUser) auth.getPrincipal()).role()).isEqualTo(UserRole.ADMIN);
        assertThat(auth.getAuthorities()).extracting(GrantedAuthority::getAuthority).containsExactly("ROLE_ADMIN");
        verify(chain).doFilter(org.mockito.ArgumentMatchers.eq(request), org.mockito.ArgumentMatchers.any());
    }

    @Test
    void suspendedUserIsLeftAnonymous_TC080() throws Exception {
        when(userRepository.findAuthStateById(userId)).thenReturn(Optional.of(state(UserRole.USER, UserStatus.SUSPENDED)));

        MockHttpServletRequest request = requestWithToken();
        filter.doFilter(request, new MockHttpServletResponse(), chain);

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        verify(chain).doFilter(org.mockito.ArgumentMatchers.eq(request), org.mockito.ArgumentMatchers.any());
    }

    @Test
    void deletedUserIsLeftAnonymous_TC080() throws Exception {
        when(userRepository.findAuthStateById(userId)).thenReturn(Optional.empty());

        MockHttpServletRequest request = requestWithToken();
        filter.doFilter(request, new MockHttpServletResponse(), chain);

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        verify(chain).doFilter(org.mockito.ArgumentMatchers.eq(request), org.mockito.ArgumentMatchers.any());
    }

    private MockHttpServletRequest requestWithToken() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/users/me");
        request.setCookies(new Cookie(AuthCookieService.ACCESS_COOKIE_NAME, "valid"));
        return request;
    }

    private static UserAuthState state(UserRole role, UserStatus status) {
        return new UserAuthState() {
            @Override
            public UserRole getRole() {
                return role;
            }

            @Override
            public UserStatus getStatus() {
                return status;
            }
        };
    }
}

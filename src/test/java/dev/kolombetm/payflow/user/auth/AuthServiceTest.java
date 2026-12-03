package dev.kolombetm.payflow.user.auth;

import dev.kolombetm.payflow.user.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class AuthServiceTest {
    @Mock
    AuthenticationManager authenticationManager;
    @Mock
    UserService userService;
    @Mock
    TokenService tokenService;

    private final JwtProperties jwtProperties =
            new JwtProperties("test-only-secret-0123456789abcdef0123456789", Duration.ofMinutes(15));


    AuthService authService;

    @BeforeEach
    void setUp() {
        authService = new AuthService(authenticationManager, userService, tokenService, jwtProperties);
    }

    @Test
    void loginReturnsCorrectToken() {
        UserDetails principal = User.withUsername("test@token.com")
                .password("password123")
                .roles("USER")
                .build();
        Authentication authentication = UsernamePasswordAuthenticationToken.authenticated(
                principal,
                null,
                principal.getAuthorities());
        when(authenticationManager.authenticate(any())).thenReturn(authentication);

        AppUser appUser = new AppUser("test@token.com", "{bcrypt}hash", UserRole.USER);
        when(userService.getUserByEmail(principal.getUsername())).thenReturn(appUser);
        when(tokenService.issue(appUser.getId(), UserRole.USER)).thenReturn("token-value");
        TokenResponse response = authService.login(new LoginRequest("test@token.com", "password123"));

        assertThat(response.accessToken()).isEqualTo("token-value");
        assertThat(response.tokenType()).isEqualTo("Bearer");
        assertThat(response.expiresIn()).isEqualTo(900);
    }

    @Test
    void loginRequestContainsWrongData() {
        when(authenticationManager.authenticate(any())).thenThrow(new BadCredentialsException("bad"));

        assertThatThrownBy(() -> authService.login(new LoginRequest("test@token.com", "password123")))
        .isInstanceOf(BadCredentialsException.class);

        verifyNoInteractions(userService, tokenService);
    }

    @Test
    void registrationAlwaysCreatesUserWithUserRole() {
        authService.register(new RegisterRequest("test@register.com", "password123"));

        verify(userService).createUser("test@register.com", "password123", UserRole.USER);
    }
}

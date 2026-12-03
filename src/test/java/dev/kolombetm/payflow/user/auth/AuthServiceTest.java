package dev.kolombetm.payflow.user.auth;

import dev.kolombetm.payflow.user.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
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
    @Mock
    AppUserRepository appUserRepository;

    private final PasswordEncoder passwordEncoder = PasswordEncoderFactories.createDelegatingPasswordEncoder();
    private final JwtProperties jwtProperties =
            new JwtProperties("test-only-secret-0123456789abcdef0123456789", Duration.ofMinutes(15));


    AuthService authService;

    @BeforeEach
    void setUp() {
        authService = new AuthService(authenticationManager, userService, tokenService, jwtProperties, appUserRepository, passwordEncoder);
    }

    @Test
    void userCanBeRegistered(){
        ArgumentCaptor<AppUser> appUserArgumentCaptor = ArgumentCaptor.forClass(AppUser.class);
        when(appUserRepository.existsByEmail("test@example.com")).thenReturn(false);
        when(appUserRepository.save(any(AppUser.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        authService.register(new RegisterRequest("test@Example.com", "password123"));

        verify(appUserRepository).save(appUserArgumentCaptor.capture());

        assertThat(appUserArgumentCaptor.getValue().getEmail()).isEqualTo("test@example.com");
        assertThat(appUserArgumentCaptor.getValue().getPassword()).isNotEqualTo("password123");
        assertThat(appUserArgumentCaptor.getValue().getRole()).isEqualTo(UserRole.USER);
        assertThat(passwordEncoder.matches("password123", appUserArgumentCaptor.getValue().getPassword())).isEqualTo(true);
    }

    @Test
    void registerUserThrowsExceptionWhenEmailAlreadyRegistered(){
        when(appUserRepository.existsByEmail("test@example.com")).thenReturn(true);

        assertThatThrownBy(()->{
            authService.register(new RegisterRequest("test@Example.com", "password123"));
        }).isInstanceOf(EmailAlreadyRegisteredException.class);

        verify(appUserRepository, never()).save(any(AppUser.class));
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
    }
}

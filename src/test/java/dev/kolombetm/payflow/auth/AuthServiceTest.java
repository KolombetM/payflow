package dev.kolombetm.payflow.auth;

import dev.kolombetm.payflow.account.AccountService;
import dev.kolombetm.payflow.user.AppUser;
import dev.kolombetm.payflow.user.AppUserRepository;
import dev.kolombetm.payflow.user.UserRole;
import dev.kolombetm.payflow.user.UserService;
import dev.kolombetm.payflow.user.auth.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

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
        when(userService.getUserByEmail(principal.getUsername())).thenReturn(Optional.of(appUser));
        when(tokenService.issue(appUser.getId(), UserRole.USER)).thenReturn("token-value");
        TokenResponse response = authService.login(new LoginRequest("test@token.com", "password123"));
    }
}

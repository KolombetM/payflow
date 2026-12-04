package dev.kolombetm.payflow.user.auth;

import dev.kolombetm.payflow.security.SecurityConfig;
import dev.kolombetm.payflow.user.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AuthController.class)
@Import(SecurityConfig.class)
public class AuthControllerTest {

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    private AuthService authService;
    @MockitoBean
    JwtDecoder jwtDecoder;

    @Test
    void registerUserReturns201() throws Exception {
        AppUser appUser = new AppUser("test@example.com", "password123", UserRole.USER);
        when(authService.register(any())).thenReturn(appUser);

        mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "email": "%s", "password": "%s"}
                                """.formatted(appUser.getEmail(), "password123")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value(appUser.getEmail()))
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.role").value("USER"));
    }

    @Test
    void registerUserReturns409WhenEmailAlreadyRegistered() throws Exception {
        String email = "test@example.com";
        when(authService.register(any())).thenThrow(new EmailAlreadyRegisteredException(email));

        mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "email": "%s", "password": "%s"}
                                """.formatted(email, "password123")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Email: test@example.com is already registered"));
    }

    @Test
    void registerUserReturns400WhenInvalidEmailIsPresented() throws Exception {
        mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "email": "%s", "password": "%s"}
                                """.formatted("testexample.com", "password123")))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(authService);

    }

    @Test
    void loginReturns200WithCorrectCredentials() throws Exception {
        String token = "test-token";
        when(authService.login(any())).thenReturn(new TokenResponse(token, "Bearer", 900));

        mockMvc.perform(post("/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email": "%s", "password": "%s"}
                        """.formatted("test@example.com", "password123")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").value(token))
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresIn").value(900));

    }

    @Test
    void loginReturns401WithInvalidCredentials() throws Exception {
        when(authService.login(any())).thenThrow(new BadCredentialsException("Invalid email or password"));

        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                        {"email": "%s", "password": "%s"}
                        """.formatted("test@example.com", "password123")))
                .andExpect(status().is(401))
                .andExpect(jsonPath("$.detail").value("Invalid email or password"));
    }

    @Test
    void loginReturns400WhenNoEmailProvided()  throws Exception {
        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                        {"email": "%s", "password": "%s"}
                        """.formatted("testexample.com", "password123")))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(authService);
    }
}

package dev.kolombetm.payflow.user.auth;

import dev.kolombetm.payflow.security.SecurityConfig;
import dev.kolombetm.payflow.user.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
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
    UserService userService;
    @MockitoBean
    AppUserRepository appUserRepository;

    @Test
    void registerUserReturns201() throws Exception {
        AppUser appUser = new AppUser("test@example.com", "password123", UserRole.USER);
        when(userService.register(any())).thenReturn(appUser);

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
    void registerUserThrows409WhenEmailAlreadyRegistered() throws Exception {
        String email = "test@example.com";
        when(userService.register(any())).thenThrow(new EmailAlreadyRegisteredException(email));

        mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "email": "%s", "password": "%s"}
                                """.formatted(email, "password123")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Email: test@example.com is already registered"));
        verify(appUserRepository, never()).save(any());
    }

    @Test
    void registerUserThrows400WhenInvalidEmailIsPresented() throws Exception {
        mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "email": "%s", "password": "%s"}
                                """.formatted("testexample.com", "password123")))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(userService);

    }
}

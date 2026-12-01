package dev.kolombetm.payflow.user.auth;

import dev.kolombetm.payflow.security.SecurityConfig;
import dev.kolombetm.payflow.user.AppUser;
import dev.kolombetm.payflow.user.UserRole;
import dev.kolombetm.payflow.user.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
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

    @Test
    void registerUserReturns201() throws Exception {
        AppUser appUser = new AppUser("test@example.com", "password123", UserRole.USER);
        when(userService.register(any())).thenReturn(appUser);

        mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "email": "%s", "password": "%s"}))
                                """.formatted(appUser.getEmail(), appUser.getPassword())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$email").value(appUser.getEmail()))
                .andExpect(jsonPath("$password").doesNotExist())
                .andExpect(jsonPath("$role").value("USER"));
    }

}

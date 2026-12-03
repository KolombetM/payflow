package dev.kolombetm.payflow.user;

import dev.kolombetm.payflow.user.auth.RegisterRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.mockito.ArgumentMatchers.any;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class UserServiceTest {

    @Mock
    AppUserRepository appUserRepository;

    private final PasswordEncoder passwordEncoder = PasswordEncoderFactories.createDelegatingPasswordEncoder();
    UserService userService;

    @BeforeEach
    void setUp() {
        userService = new UserService(appUserRepository, passwordEncoder);
    }

    @Test
    void userCanBeRegistered(){
        ArgumentCaptor<AppUser> appUserArgumentCaptor = ArgumentCaptor.forClass(AppUser.class);
        when(appUserRepository.existsByEmail("test@example.com")).thenReturn(false);
        when(appUserRepository.save(any(AppUser.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        userService.register(new RegisterRequest("test@Example.com", "password123"));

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
            userService.register(new RegisterRequest("test@Example.com", "password123"));
        }).isInstanceOf(EmailAlreadyRegisteredException.class);

        verify(appUserRepository, never()).save(any(AppUser.class));
    }
}

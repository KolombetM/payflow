package dev.kolombetm.payflow.user.admin;

import dev.kolombetm.payflow.user.UserRole;
import dev.kolombetm.payflow.user.UserService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.DefaultApplicationArguments;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class AdminBootstrapTest {
    @Mock
    UserService userService;

    private static final String EMAIL = "admin@payflow.dev";
    private static final String PASSWORD = "admin-password";

    private void runWith(AdminProperties properties) throws Exception {
        new AdminBootstrap(properties, userService).run(new DefaultApplicationArguments());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void skipsWhenNotConfigured(String value) throws Exception {
        runWith(new AdminProperties(value, value));

        verifyNoInteractions(userService);
    }

    @Test
    void skipsWhenOnlyEmailIsSet() throws Exception {
        runWith(new AdminProperties(EMAIL, null));

        verifyNoInteractions(userService);
    }

    @Test
    void skipsWhenOnlyPasswordIsSet() throws Exception {
        runWith(new AdminProperties(null, PASSWORD));

        verifyNoInteractions(userService);
    }

    @Test
    void doesNothingWhenAdminAlreadyExists() throws Exception {
        when(userService.existsByEmail(EMAIL)).thenReturn(true);

        runWith(new AdminProperties(EMAIL, PASSWORD));

        verify(userService, never()).createUser(any(), any(), any());
    }

    @Test
    void createsAdminWhenMissing() throws Exception {
        when(userService.existsByEmail(EMAIL)).thenReturn(false);

        runWith(new AdminProperties(EMAIL, PASSWORD));

        verify(userService).createUser(EMAIL,PASSWORD, UserRole.ADMIN);
    }
}

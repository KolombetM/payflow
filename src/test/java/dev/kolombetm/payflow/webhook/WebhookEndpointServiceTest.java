package dev.kolombetm.payflow.webhook;

import dev.kolombetm.payflow.TestcontainersConfiguration;
import dev.kolombetm.payflow.user.AppUser;
import dev.kolombetm.payflow.user.UserRole;
import dev.kolombetm.payflow.user.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
public class WebhookEndpointServiceTest {
    @Autowired
    WebhookEndpointService webhookEndpointService;
    @Autowired
    UserService userService;
    @Autowired
    JdbcTemplate jdbcTemplate;

    private AppUser user;
    private String url;

    @BeforeEach
    void setUp() {
        user = userService.createUser("user-" + UUID.randomUUID() + "@example.com", "password123", UserRole.USER);
        url = "http://localhost:8080/" + UUID.randomUUID();
    }

    @Test
    void registerSavesActiveEndpointWithCorrectSecret() {
        WebhookEndpoint webhookEndpoint = webhookEndpointService.register(user.getId(), url);

        assertThat(webhookEndpoint.getSecret()).startsWith("whsec_");
        assertThat(webhookEndpoint.isActive()).isTrue();
        assertThat(webhookEndpointService.findActive(user.getId()))
                .extracting(WebhookEndpoint::getId)
                .contains(webhookEndpoint.getId());
    }

    @Test
    void twoEndpointsGetDifferentSecrets() {
        WebhookEndpoint webhookEndpoint1 = webhookEndpointService.register(user.getId(), url);
        WebhookEndpoint webhookEndpoint2 = webhookEndpointService.register(user.getId(), url);

        assertThat(webhookEndpoint1.getId().toString()).isNotEqualTo(webhookEndpoint2.getId().toString());
        assertThat(webhookEndpoint1.getSecret()).isNotEqualTo(webhookEndpoint2.getSecret());
    }

    @Test
    void creatingEndpointThrowsExceptionWhenUrlIsInvalid() {
        assertThatThrownBy(() -> webhookEndpointService.register(user.getId(), "ftp://127.0.0.1:8080"))
                .isInstanceOf(InvalidWebhookUrlException.class);
        assertThatThrownBy(() -> webhookEndpointService.register(user.getId(), "not a url"))
                .isInstanceOf(InvalidWebhookUrlException.class);
        assertThatThrownBy(() -> webhookEndpointService.register(user.getId(), "example.com/hook"))
                .isInstanceOf(InvalidWebhookUrlException.class);
    }

    @Test
    void deleteEndpointPreventEndpointFromBeingReturnedByFindActiveButNotDeleteItFromDB() {
        WebhookEndpoint webhookEndpoint = webhookEndpointService.register(user.getId(), url);
        webhookEndpointService.deactivate(webhookEndpoint.getId(), user.getId());

        assertThat(webhookEndpointService.findActive(user.getId()))
                .extracting(WebhookEndpoint::getId)
                .doesNotContain(webhookEndpoint.getId());

        Boolean active = jdbcTemplate.queryForObject(
                "select active from webhook_endpoints where id = ?",
                Boolean.class,
                webhookEndpoint.getId());
        assertThat(active).isFalse();
    }

    @Test
    void userBCannotDeactivateUsersAEndpoint() {
        WebhookEndpoint webhookEndpoint = webhookEndpointService.register(user.getId(), url);
        AppUser userB = userService.createUser("user-" + UUID.randomUUID() + "@example.com", "password123", UserRole.USER);

        assertThatThrownBy(() -> webhookEndpointService.deactivate(webhookEndpoint.getId(), userB.getId()))
                .isInstanceOf(WebhookEndpointNotFoundException.class);

        assertThat(webhookEndpointService.findActive(user.getId()))
                .extracting(WebhookEndpoint::getId)
                .contains(webhookEndpoint.getId());

        Boolean active = jdbcTemplate.queryForObject(
                "select active from webhook_endpoints where id = ?",
                Boolean.class,
                webhookEndpoint.getId());
        assertThat(active).isTrue();
    }
}

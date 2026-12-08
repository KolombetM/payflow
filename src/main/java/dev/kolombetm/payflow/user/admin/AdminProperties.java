package dev.kolombetm.payflow.user.admin;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.StringUtils;

@ConfigurationProperties("payflow.admin")
public record AdminProperties(
        String email,
        String password
) {
    public boolean isConfigured() {
        return StringUtils.hasText(email) && StringUtils.hasText(password);
    }
}

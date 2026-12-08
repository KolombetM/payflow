package dev.kolombetm.payflow.user.admin;

import dev.kolombetm.payflow.user.AppUser;
import dev.kolombetm.payflow.user.UserRole;
import dev.kolombetm.payflow.user.UserService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Component
public class AdminBootstrap implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(AdminBootstrap.class);

    private final AdminProperties adminProperties;
    private final UserService userService;

    public AdminBootstrap(AdminProperties adminProperties, UserService userService) {
        this.adminProperties = adminProperties;
        this.userService = userService;
    }

    @Override
    public void run(ApplicationArguments args) throws Exception {
        if (!adminProperties.isConfigured()) {
            log.info("Admin bootstrap skipped: payflow.admin.email / payflow.admin.password not set");
            return;
        }

        if (userService.existsByEmail(adminProperties.email())) {
            log.info("Admin {} already exists", adminProperties.email());
            return;
        }

        userService.createUser(adminProperties.email(), adminProperties.password(), UserRole.ADMIN);
        log.info("Admin {} created", adminProperties.email());
    }
}

package dev.kolombetm.payflow.user;

import dev.kolombetm.payflow.user.auth.RegisterRequest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Service
public class UserService {
    private final AppUserRepository appUserRepository;
    private final PasswordEncoder passwordEncoder;

    public UserService(AppUserRepository appUserRepository, PasswordEncoder passwordEncoder) {
        this.appUserRepository = appUserRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public AppUser createUser(String email, String rawPassword, UserRole role) {
        email = email.toLowerCase(Locale.ROOT);
        if (appUserRepository.existsByEmail(email)) {
            throw new EmailAlreadyRegisteredException(email);
        }
        AppUser user =  new AppUser(email, passwordEncoder.encode(rawPassword), role);
        return appUserRepository.save(user);
    }

    @Transactional(readOnly = true)
    public AppUser getUserByEmail(String email) {
        return appUserRepository.findByEmail(email).orElseThrow(() -> new IllegalStateException("User " + email + " authenticated but not found"));
    }

    @Transactional(readOnly = true)
    public boolean existsByEmail(String email) {
        email = email.toLowerCase(Locale.ROOT);
        return appUserRepository.existsByEmail(email);
    }
}

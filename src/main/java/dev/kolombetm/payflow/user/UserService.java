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
    public AppUser register(RegisterRequest registerRequest) {
        String email = registerRequest.email().toLowerCase(Locale.ROOT);
        if (appUserRepository.existsByEmail(email)) {
            throw new EmailAlreadyRegisteredException(email);
        }
        AppUser user =  new AppUser(email, passwordEncoder.encode(registerRequest.password()), UserRole.USER);
        return appUserRepository.save(user);
    }

    @Transactional(readOnly = true)
    public AppUser getUserByEmail(String email) {
        return appUserRepository.findByEmail(email).orElseThrow();
    }
}

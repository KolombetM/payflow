package dev.kolombetm.payflow.user.auth;

import dev.kolombetm.payflow.user.*;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Service
public class AuthService {

    private final AuthenticationManager authenticationManager;
    private final UserService userService;
    private final TokenService tokenService;
    private final JwtProperties jwtProperties;
    private final AppUserRepository appUserRepository;
    private final PasswordEncoder passwordEncoder;

    public AuthService(AuthenticationManager authenticationManager, UserService userService, TokenService tokenService, JwtProperties jwtProperties, AppUserRepository appUserRepository, PasswordEncoder passwordEncoder) {
        this.authenticationManager = authenticationManager;
        this.userService = userService;
        this.tokenService = tokenService;
        this.jwtProperties = jwtProperties;
        this.appUserRepository = appUserRepository;
        this.passwordEncoder = passwordEncoder;
    }

    public TokenResponse login(LoginRequest loginRequest) {
        Authentication authentication = authenticationManager.authenticate(UsernamePasswordAuthenticationToken.unauthenticated(loginRequest.email(), loginRequest.password()));
        UserDetails principal = (UserDetails) authentication.getPrincipal();
        AppUser user = userService.getUserByEmail(principal.getUsername());
        String token = tokenService.issue(user.getId(), user.getRole());
        return new TokenResponse(token, "Bearer", jwtProperties.ttl().toSeconds());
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
}

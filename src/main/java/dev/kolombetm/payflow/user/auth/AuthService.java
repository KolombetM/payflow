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

    public AuthService(AuthenticationManager authenticationManager, UserService userService, TokenService tokenService, JwtProperties jwtProperties) {
        this.authenticationManager = authenticationManager;
        this.userService = userService;
        this.tokenService = tokenService;
        this.jwtProperties = jwtProperties;
    }

    public TokenResponse login(LoginRequest loginRequest) {
        Authentication authentication = authenticationManager.authenticate(UsernamePasswordAuthenticationToken.unauthenticated(loginRequest.email(), loginRequest.password()));
        UserDetails principal = (UserDetails) authentication.getPrincipal();
        AppUser user = userService.getUserByEmail(principal.getUsername());
        String token = tokenService.issue(user.getId(), user.getRole());
        return new TokenResponse(token, "Bearer", jwtProperties.ttl().toSeconds());
    }


    public AppUser register(RegisterRequest request) {
        return userService.createUser(request.email(), request.password(), UserRole.USER);
    }
}

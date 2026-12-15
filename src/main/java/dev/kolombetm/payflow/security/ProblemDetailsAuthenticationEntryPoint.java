package dev.kolombetm.payflow.security;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.server.resource.web.BearerTokenAuthenticationEntryPoint;
import org.springframework.security.web.AuthenticationEntryPoint;

import java.io.IOException;

public class ProblemDetailsAuthenticationEntryPoint implements AuthenticationEntryPoint {
    private final AuthenticationEntryPoint standard = new BearerTokenAuthenticationEntryPoint();
    private final ProblemDetailsWriter writer;

    ProblemDetailsAuthenticationEntryPoint(ProblemDetailsWriter writer) {
        this.writer = writer;
    }

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response, AuthenticationException authException) throws IOException, ServletException {
        standard.commence(request, response, authException);
        HttpStatus status = HttpStatus.valueOf(response.getStatus());

        String detail = authException instanceof OAuth2AuthenticationException
                ? "Invalid or expired access token"
                : "Authentication required";

        writer.write(response, status, detail);
    }
}

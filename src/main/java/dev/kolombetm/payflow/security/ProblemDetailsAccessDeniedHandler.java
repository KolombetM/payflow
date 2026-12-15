package dev.kolombetm.payflow.security;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.oauth2.server.resource.web.access.BearerTokenAccessDeniedHandler;
import org.springframework.security.web.access.AccessDeniedHandler;

import java.io.IOException;

class ProblemDetailsAccessDeniedHandler implements AccessDeniedHandler {
    private final AccessDeniedHandler standard = new BearerTokenAccessDeniedHandler();
    private final ProblemDetailsWriter writer;

    ProblemDetailsAccessDeniedHandler(ProblemDetailsWriter writer) {
        this.writer = writer;
    }

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response,
                       AccessDeniedException exception) throws IOException, ServletException {
        standard.handle(request, response, exception);   // статус 403 + заголовок
        writer.write(response, HttpStatus.valueOf(response.getStatus()), "Access denied");
    }
}
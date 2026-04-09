package com.foodrescue.app.shared.exception;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.access.AccessDeniedException;

class GlobalExceptionHandlerTest {

    private GlobalExceptionHandler handler;
    private MockHttpServletRequest request;

    @BeforeEach
    void setUp() {
        handler = new GlobalExceptionHandler();
        request = new MockHttpServletRequest("GET", "/v1/test");
    }

    @Test
    void shouldHandle409ConflictException() {
        ResponseEntity<ProblemDetail> response = handler.handleConflict(
            new ConflictException("Duplicate entry"), request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        ProblemDetail body = response.getBody();
        assertThat(body).isNotNull();
        assertThat(body.getDetail()).isEqualTo("Operation conflict");
        assertThat(body.getTitle()).isEqualTo("Conflict");
        assertThat(body.getProperties()).containsKey("timestamp");
        assertThat(body.getProperties().get("path")).isEqualTo("/v1/test");
        assertThat(body.getProperties().get("details")).isEqualTo(List.of());
        assertThat(body.getProperties().get("errorCode")).isEqualTo(ErrorCode.CONFLICT.name());
    }

    @Test
    void shouldHandle404ResourceNotFoundException() {
        ResponseEntity<ProblemDetail> response = handler.handleResourceNotFound(
            new ResourceNotFoundException("Store not found: 5"), request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(response.getBody().getDetail()).isEqualTo("Resource not found");
        assertThat(response.getBody().getProperties().get("errorCode")).isEqualTo(ErrorCode.STORE_NOT_FOUND.name());
    }

    @Test
    void shouldHandle401UnauthorizedException() {
        ResponseEntity<ProblemDetail> response = handler.handleUnauthorized(
            new UnauthorizedException("Invalid token"), request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(response.getBody().getDetail()).isEqualTo("Authentication required");
        assertThat(response.getBody().getProperties().get("errorCode")).isEqualTo(ErrorCode.UNAUTHORIZED.name());
    }

    @Test
    void shouldHandle403AccessDenied() {
        ResponseEntity<ProblemDetail> response = handler.handleAccessDenied(
            new AccessDeniedException("Forbidden"), request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(response.getBody().getDetail()).isEqualTo("Access denied");
    }

    @Test
    void shouldHandle422IllegalState() {
        ResponseEntity<ProblemDetail> response = handler.handleIllegalState(
            new IllegalStateException("Bad state"), request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
        assertThat(response.getBody().getDetail()).isEqualTo("Operation not allowed in current state");
    }

    @Test
    void shouldHandle500GenericException() {
        ResponseEntity<ProblemDetail> response = handler.handleGeneric(
            new RuntimeException("Boom"), request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(response.getBody().getDetail()).isEqualTo("Unexpected error");
    }

    @Test
    void shouldIncludeInstanceUri() {
        request = new MockHttpServletRequest("POST", "/v1/orders/reserve");
        ResponseEntity<ProblemDetail> response = handler.handleConflict(
            new ConflictException("Already reserved"), request);

        assertThat(response.getBody().getInstance().toString()).isEqualTo("/v1/orders/reserve");
    }

    @Test
    void shouldIncludeStandardPropertiesInBody() {
        ResponseEntity<ProblemDetail> response = handler.handleResourceNotFound(
            new ResourceNotFoundException("Not found"), request);

        ProblemDetail body = response.getBody();
        assertThat(body.getProperties()).containsKeys("timestamp", "error", "message", "path", "details");
        assertThat(body.getProperties().get("error")).isEqualTo("Not Found");
        assertThat(body.getProperties().get("message")).isEqualTo("Resource not found");
    }
}

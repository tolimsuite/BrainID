package cn.tolim.brainid.support;

import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.protocol.oauth20.common.exceptions.InvalidTokenException;
import cn.tolim.brainid.communal.protocol.oauth20.common.exceptions.OAuth2Exception;
import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.BindException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.util.Locale;

@RestControllerAdvice
public class OAuthExceptionHandler {

    private static final Logger LOGGER = LoggerFactory.getLogger(OAuthExceptionHandler.class);

    private final String problemTypeBaseUri;

    public OAuthExceptionHandler(
            @Value("${brainid.problem.type-base-uri}") String problemTypeBaseUri) {
        this.problemTypeBaseUri = problemTypeBaseUri;
    }

    @ExceptionHandler(ResponseStatusException.class)
    ProblemDetail responseStatus(ResponseStatusException exception) {
        HttpStatus status = HttpStatus.valueOf(exception.getStatusCode().value());
        return problem(status, status == HttpStatus.UNAUTHORIZED
                ? "UNAUTHORIZED" : "REQUEST_REJECTED", status.getReasonPhrase());
    }

    @ExceptionHandler(AuthenticationException.class)
    ProblemDetail authentication(AuthenticationException exception) {
        return problem(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED",
                "Authentication failed");
    }

    @ExceptionHandler(AccessDeniedException.class)
    ProblemDetail accessDenied(AccessDeniedException exception) {
        return problem(HttpStatus.FORBIDDEN, "ACCESS_DENIED",
                "Access was denied");
    }

    @ExceptionHandler(NotFoundException.class)
    ProblemDetail notFound(NotFoundException exception) {
        String code = exception.getCode() == null
                ? "APPLICATION_NOT_FOUND" : exception.getCode();
        return problem(HttpStatus.NOT_FOUND, code, exception.getMessage());
    }

    @ExceptionHandler(ConflictException.class)
    ProblemDetail conflict(ConflictException exception) {
        String code = exception.getCode() == null
                ? "CONFLICT" : exception.getCode();
        return problem(HttpStatus.CONFLICT, code, exception.getMessage());
    }

    @ExceptionHandler(ValidationException.class)
    ProblemDetail validation(ValidationException exception) {
        String code = exception.getCode() == null
                ? "VALIDATION_FAILED" : exception.getCode();
        return problem(HttpStatus.BAD_REQUEST, code, exception.getMessage());
    }

    @ExceptionHandler(InvalidTokenException.class)
    ProblemDetail invalidToken(InvalidTokenException exception) {
        return problem(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED",
                "Authentication failed");
    }

    @ExceptionHandler(OAuth2Exception.class)
    ProblemDetail oauthProtocol(OAuth2Exception exception) {
        return problem(HttpStatus.BAD_REQUEST, "INVALID_REQUEST", "OAuth request rejected");
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ProblemDetail unreadableRequest(HttpMessageNotReadableException exception) {
        return problem(HttpStatus.BAD_REQUEST, "AUTHORIZATION_INPUT_INVALID",
                "Authorization request is invalid");
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    ProblemDetail invalidParameter(MethodArgumentTypeMismatchException exception) {
        return problem(HttpStatus.BAD_REQUEST, "AUTHORIZATION_INPUT_INVALID",
                "Authorization request is invalid");
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ProblemDetail bodyValidation(MethodArgumentNotValidException exception) {
        return problem(HttpStatus.BAD_REQUEST, "AUTHORIZATION_INPUT_INVALID",
                "Authorization request is invalid");
    }

    @ExceptionHandler({BindException.class,
            MissingServletRequestParameterException.class,
            ConstraintViolationException.class})
    ProblemDetail invalidRequest(Exception exception) {
        return problem(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "Request validation failed");
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    ProblemDetail methodNotAllowed(HttpRequestMethodNotSupportedException exception) {
        return problem(HttpStatus.METHOD_NOT_ALLOWED, "METHOD_NOT_ALLOWED",
                "Request method is not supported");
    }

    @ExceptionHandler(Exception.class)
    ProblemDetail unexpected(Exception exception) {
        String traceId = MDC.get(OAuthTraceFilter.TRACE_ID);
        LOGGER.error("Unhandled OAuth API failure, traceId={}", traceId, exception);
        ProblemDetail problem = ProblemDetail.forStatus(HttpStatus.INTERNAL_SERVER_ERROR);
        problem.setType(problemType("authorization_unavailable"));
        problem.setTitle("Authorization unavailable");
        problem.setProperty("code", "AUTHORIZATION_UNAVAILABLE");
        problem.setProperty("traceId", traceId);
        return problem;
    }

    private ProblemDetail problem(HttpStatus status, String code, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setType(problemType(code.toLowerCase(Locale.ROOT)));
        problem.setTitle(status.getReasonPhrase());
        problem.setProperty("code", code);
        problem.setProperty("traceId", MDC.get(OAuthTraceFilter.TRACE_ID));
        return problem;
    }

    private URI problemType(String name) {
        return UriComponentsBuilder.fromUriString(problemTypeBaseUri)
                .pathSegment(name)
                .build()
                .toUri();
    }
}

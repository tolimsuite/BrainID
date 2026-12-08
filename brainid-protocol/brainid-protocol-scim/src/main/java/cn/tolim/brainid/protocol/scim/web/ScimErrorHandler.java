package cn.tolim.brainid.protocol.scim.web;

import java.util.stream.Collectors;

import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.ForbiddenException;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.UnauthorizedException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.logger.fields.LogFields;
import cn.tolim.brainid.protocol.scim.error.ScimErrorType;
import cn.tolim.brainid.protocol.scim.error.ScimException;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestControllerAdvice(basePackageClasses = ScimUserController.class)
@Order(Ordered.HIGHEST_PRECEDENCE)
public class ScimErrorHandler {

    public static final MediaType SCIM_MEDIA_TYPE = MediaType.parseMediaType("application/scim+json");

    private static final Logger log = LoggerFactory.getLogger(ScimErrorHandler.class);

    @ExceptionHandler(ScimException.class)
    public ResponseEntity<ScimError> handleScimException(
            ScimException exception, HttpServletRequest request) {
        ScimErrorType type = exception.type();
        return respond(type.status(), type.scimType(), exception.getMessage(), exception.getCode(), request);
    }

    @ExceptionHandler(UnauthorizedException.class)
    public ResponseEntity<ScimError> handleUnauthorized(
            UnauthorizedException exception, HttpServletRequest request) {
        ResponseEntity<ScimError> response = respond(
                HttpStatus.UNAUTHORIZED.value(), null, exception.getMessage(), exception.getCode(), request);
        return ResponseEntity.status(response.getStatusCode())
                .header(HttpHeaders.WWW_AUTHENTICATE, "Bearer")
                .contentType(SCIM_MEDIA_TYPE)
                .body(response.getBody());
    }

    @ExceptionHandler(ForbiddenException.class)
    public ResponseEntity<ScimError> handleForbidden(
            ForbiddenException exception, HttpServletRequest request) {
        return respond(HttpStatus.FORBIDDEN.value(), null, exception.getMessage(), exception.getCode(), request);
    }

    @ExceptionHandler(NotFoundException.class)
    public ResponseEntity<ScimError> handleNotFound(
            NotFoundException exception, HttpServletRequest request) {
        return respond(HttpStatus.NOT_FOUND.value(), null, exception.getMessage(), exception.getCode(), request);
    }

    @ExceptionHandler(ConflictException.class)
    public ResponseEntity<ScimError> handleConflict(
            ConflictException exception, HttpServletRequest request) {
        return respond(
                HttpStatus.CONFLICT.value(),
                ScimErrorType.UNIQUENESS.scimType(),
                exception.getMessage(),
                exception.getCode(),
                request);
    }

    @ExceptionHandler(ValidationException.class)
    public ResponseEntity<ScimError> handleValidation(
            ValidationException exception, HttpServletRequest request) {
        return respond(
                HttpStatus.BAD_REQUEST.value(),
                ScimErrorType.INVALID_VALUE.scimType(),
                exception.getMessage(),
                exception.getCode(),
                request);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ScimError> handleInvalidBody(
            MethodArgumentNotValidException exception, HttpServletRequest request) {
        String detail = exception.getBindingResult().getFieldErrors().stream()
                .map(error -> error.getField() + ": " + error.getDefaultMessage())
                .collect(Collectors.joining("; "));
        return invalidValue(detail, request);
    }

    @ExceptionHandler(HandlerMethodValidationException.class)
    public ResponseEntity<ScimError> handleMethodValidation(
            HandlerMethodValidationException exception, HttpServletRequest request) {
        return invalidValue("request validation failed", request);
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<ScimError> handleMissingParameter(
            MissingServletRequestParameterException exception, HttpServletRequest request) {
        return invalidValue("missing request parameter: " + exception.getParameterName(), request);
    }

    @ExceptionHandler(MissingRequestHeaderException.class)
    public ResponseEntity<ScimError> handleMissingHeader(
            MissingRequestHeaderException exception, HttpServletRequest request) {
        return invalidValue("missing request header: " + exception.getHeaderName(), request);
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ScimError> handleTypeMismatch(
            MethodArgumentTypeMismatchException exception, HttpServletRequest request) {
        return invalidValue("invalid value for parameter: " + exception.getName(), request);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ScimError> handleUnreadableBody(
            HttpMessageNotReadableException exception, HttpServletRequest request) {
        return respond(
                HttpStatus.BAD_REQUEST.value(),
                ScimErrorType.INVALID_SYNTAX.scimType(),
                "request body is missing or malformed",
                ScimErrorType.INVALID_SYNTAX.name(),
                request);
    }

    private static ResponseEntity<ScimError> invalidValue(String detail, HttpServletRequest request) {
        return respond(
                HttpStatus.BAD_REQUEST.value(),
                ScimErrorType.INVALID_VALUE.scimType(),
                detail,
                ScimErrorType.INVALID_VALUE.name(),
                request);
    }

    private static ResponseEntity<ScimError> respond(
            int status, String scimType, String detail, String code, HttpServletRequest request) {
        log.info("scim request failed {}", LogFields.of()
                .with("method", request.getMethod())
                .with("path", request.getRequestURI())
                .with("code", code)
                .text());
        return ResponseEntity.status(status)
                .contentType(SCIM_MEDIA_TYPE)
                .body(ScimError.of(status, scimType, detail));
    }
}
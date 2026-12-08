package cn.tolim.brainid.communal.web.error;

import java.util.stream.Collectors;

import cn.tolim.brainid.communal.context.scope.RequestContexts;
import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.DomainException;
import cn.tolim.brainid.communal.core.error.ForbiddenException;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.TooManyRequestsException;
import cn.tolim.brainid.communal.core.error.UnauthorizedException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.logger.fields.LogFields;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

@RestControllerAdvice
public class ApiExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

    @ExceptionHandler(UnauthorizedException.class)
    public ResponseEntity<ApiError> handleUnauthorized(UnauthorizedException exception, HttpServletRequest request) {
        return clientError(HttpStatus.UNAUTHORIZED, exception, request);
    }

    @ExceptionHandler(ForbiddenException.class)
    public ResponseEntity<ApiError> handleForbidden(ForbiddenException exception, HttpServletRequest request) {
        return clientError(HttpStatus.FORBIDDEN, exception, request);
    }

    @ExceptionHandler(NotFoundException.class)
    public ResponseEntity<ApiError> handleNotFound(NotFoundException exception, HttpServletRequest request) {
        return clientError(HttpStatus.NOT_FOUND, exception, request);
    }

    @ExceptionHandler(ConflictException.class)
    public ResponseEntity<ApiError> handleConflict(ConflictException exception, HttpServletRequest request) {
        return clientError(HttpStatus.CONFLICT, exception, request);
    }

    @ExceptionHandler(ValidationException.class)
    public ResponseEntity<ApiError> handleValidation(ValidationException exception, HttpServletRequest request) {
        return clientError(HttpStatus.BAD_REQUEST, exception, request);
    }

    @ExceptionHandler(TooManyRequestsException.class)
    public ResponseEntity<ApiError> handleTooManyRequests(
            TooManyRequestsException exception, HttpServletRequest request) {
        return clientError(HttpStatus.TOO_MANY_REQUESTS, exception, request);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> handleInvalidBody(
            MethodArgumentNotValidException exception, HttpServletRequest request) {
        String detail = exception.getBindingResult().getFieldErrors().stream()
                .map(error -> error.getField() + ": " + error.getDefaultMessage())
                .collect(Collectors.joining("; "));
        return clientError(HttpStatus.BAD_REQUEST, WebErrorCodes.INVALID_REQUEST, detail, request);
    }

    @ExceptionHandler(HandlerMethodValidationException.class)
    public ResponseEntity<ApiError> handleMethodValidation(
            HandlerMethodValidationException exception, HttpServletRequest request) {
        return clientError(HttpStatus.BAD_REQUEST, WebErrorCodes.INVALID_REQUEST, "request validation failed", request);
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<ApiError> handleMissingParameter(
            MissingServletRequestParameterException exception, HttpServletRequest request) {
        String detail = "missing request parameter: " + exception.getParameterName();
        return clientError(HttpStatus.BAD_REQUEST, WebErrorCodes.INVALID_REQUEST, detail, request);
    }

    @ExceptionHandler(MissingRequestHeaderException.class)
    public ResponseEntity<ApiError> handleMissingHeader(
            MissingRequestHeaderException exception, HttpServletRequest request) {
        String detail = "missing request header: " + exception.getHeaderName();
        return clientError(HttpStatus.BAD_REQUEST, WebErrorCodes.INVALID_REQUEST, detail, request);
    }

    @ExceptionHandler(MissingServletRequestPartException.class)
    public ResponseEntity<ApiError> handleMissingPart(
            MissingServletRequestPartException exception, HttpServletRequest request) {
        String detail = "missing request part: " + exception.getRequestPartName();
        return clientError(HttpStatus.BAD_REQUEST, WebErrorCodes.INVALID_REQUEST, detail, request);
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ApiError> handlePayloadTooLarge(
            MaxUploadSizeExceededException exception, HttpServletRequest request) {
        return clientError(HttpStatus.CONTENT_TOO_LARGE, WebErrorCodes.CONTENT_TOO_LARGE,
                "request payload exceeds the size limit", request);
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiError> handleTypeMismatch(
            MethodArgumentTypeMismatchException exception, HttpServletRequest request) {
        String detail = "invalid value for parameter: " + exception.getName();
        return clientError(HttpStatus.BAD_REQUEST, WebErrorCodes.INVALID_REQUEST, detail, request);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiError> handleUnreadableBody(
            HttpMessageNotReadableException exception, HttpServletRequest request) {
        return clientError(HttpStatus.BAD_REQUEST, WebErrorCodes.INVALID_REQUEST, "request body is missing or malformed", request);
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ApiError> handleMethodNotAllowed(
            HttpRequestMethodNotSupportedException exception, HttpServletRequest request) {
        return clientError(HttpStatus.METHOD_NOT_ALLOWED, WebErrorCodes.METHOD_NOT_ALLOWED, "method not allowed for this route", request);
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ApiError> handleUnsupportedMediaType(
            HttpMediaTypeNotSupportedException exception, HttpServletRequest request) {
        return clientError(HttpStatus.UNSUPPORTED_MEDIA_TYPE, WebErrorCodes.UNSUPPORTED_MEDIA_TYPE, "unsupported content type", request);
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ApiError> handleNoRoute(NoResourceFoundException exception, HttpServletRequest request) {
        return clientError(HttpStatus.NOT_FOUND, WebErrorCodes.ROUTE_NOT_FOUND, "no handler for this route", request);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiError> handleUnexpected(Exception exception, HttpServletRequest request) {
        log.error("request failed {}", LogFields.of()
                .with("method", request.getMethod())
                .with("path", request.getRequestURI())
                .with("code", WebErrorCodes.INTERNAL_ERROR)
                .text(), exception);
        ApiError error = ApiError.of(
                HttpStatus.INTERNAL_SERVER_ERROR, WebErrorCodes.INTERNAL_ERROR, null, currentTraceId());
        return respond(HttpStatus.INTERNAL_SERVER_ERROR, error);
    }

    private static ResponseEntity<ApiError> clientError(
            HttpStatus status, DomainException exception, HttpServletRequest request) {
        return clientError(status, exception.getCode(), exception.getMessage(), request);
    }

    private static ResponseEntity<ApiError> clientError(
            HttpStatus status, String code, String detail, HttpServletRequest request) {
        logClientError(request, code);
        ApiError error = ApiError.of(status, code, detail, currentTraceId());
        return respond(status, error);
    }

    private static void logClientError(HttpServletRequest request, String code) {
        log.info("request failed {}", LogFields.of()
                .with("method", request.getMethod())
                .with("path", request.getRequestURI())
                .with("code", code)
                .text());
    }

    private static ResponseEntity<ApiError> respond(HttpStatus status, ApiError error) {
        return ResponseEntity.status(status)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(error);
    }

    private static String currentTraceId() {
        return RequestContexts.current()
                .map(context -> context.traceId())
                .orElse(null);
    }
}
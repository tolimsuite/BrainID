package cn.tolim.brainid.openapi.support;

import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.identity.scim.patch.ScimPatchException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BindException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.util.UUID;

@RestControllerAdvice
public class ApiExceptionHandler {

    private static final Logger LOGGER = LoggerFactory.getLogger(ApiExceptionHandler.class);
    private static final String TRACE_ID = "traceId";

    private final String problemTypeBaseUri;

    public ApiExceptionHandler(
            @Value("${brainid.problem.type-base-uri}") String problemTypeBaseUri) {
        this.problemTypeBaseUri = problemTypeBaseUri;
    }

    @ExceptionHandler(NotFoundException.class)
    ProblemDetail notFound(NotFoundException exception, HttpServletRequest request) {
        return problem(HttpStatus.NOT_FOUND, exception.getCode(), exception.getMessage(),
                problemType("not_found"), request);
    }

    @ExceptionHandler(ConflictException.class)
    ProblemDetail conflict(ConflictException exception, HttpServletRequest request) {
        return problem(HttpStatus.CONFLICT, exception.getCode(), exception.getMessage(),
                problemType("conflict"), request);
    }

    @ExceptionHandler({ValidationException.class,
            MethodArgumentNotValidException.class,
            BindException.class,
            MissingServletRequestParameterException.class,
            MethodArgumentTypeMismatchException.class,
            ConstraintViolationException.class,
            HttpMessageNotReadableException.class})
    ProblemDetail badRequest(Exception exception, HttpServletRequest request) {
        String code = exception instanceof ValidationException validationException
                ? validationException.getCode() : "VALIDATION_FAILED";
        String detail = exception instanceof ValidationException validationException
                ? validationException.getMessage()
                : exception instanceof MethodArgumentNotValidException invalid
                ? invalid.getBindingResult().getFieldErrors().stream()
                .findFirst()
                .map(error -> error.getField() + " " + error.getDefaultMessage())
                .orElse("Request validation failed")
                : "Request validation failed";
        ProblemDetail problem = problem(HttpStatus.BAD_REQUEST, code, detail,
                problemType("validation_failed"), request);
        if (exception instanceof ScimPatchException scimPatchException) {
            problem.setProperty("scimType", scimPatchException.getScimType());
        }
        return problem;
    }

    @ExceptionHandler(NoResourceFoundException.class)
    ProblemDetail resourceNotFound(NoResourceFoundException exception, HttpServletRequest request) {
        return problem(HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND",
                "The requested resource was not found", problemType("not_found"), request);
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    ProblemDetail methodNotAllowed(HttpRequestMethodNotSupportedException exception,
                                   HttpServletRequest request) {
        return problem(HttpStatus.METHOD_NOT_ALLOWED, "METHOD_NOT_ALLOWED",
                "The HTTP method is not supported for this resource",
                problemType("method_not_allowed"), request);
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    ProblemDetail unsupportedMediaType(HttpMediaTypeNotSupportedException exception,
                                       HttpServletRequest request) {
        return problem(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "UNSUPPORTED_MEDIA_TYPE",
                "The media type is not supported for this resource",
                problemType("unsupported_media_type"), request);
    }

    @ExceptionHandler(Exception.class)
    ProblemDetail unexpected(Exception exception, HttpServletRequest request) {
        String traceId = traceId();
        LOGGER.error("Unhandled Open API failure, method={}, path={}, traceId={}",
                request.getMethod(), request.getRequestURI(), traceId, exception);
        ProblemDetail problem = ProblemDetail.forStatus(HttpStatus.INTERNAL_SERVER_ERROR);
        problem.setType(problemType("internal_error"));
        problem.setTitle("Internal server error");
        problem.setProperty("code", "INTERNAL_ERROR");
        problem.setProperty(TRACE_ID, traceId);
        return problem;
    }

    private ProblemDetail problem(HttpStatus status, String code, String detail, URI type,
                                  HttpServletRequest request) {
        String traceId = traceId();
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setType(type);
        problem.setTitle(status.getReasonPhrase());
        problem.setProperty("code", code);
        problem.setProperty(TRACE_ID, traceId);
        LOGGER.info("Open API rejected request, method={}, path={}, code={}, traceId={}",
                request.getMethod(), request.getRequestURI(), code, traceId);
        return problem;
    }

    private static String traceId() {
        String traceId = MDC.get(TRACE_ID);
        return traceId == null || traceId.isBlank() ? UUID.randomUUID().toString() : traceId;
    }

    private URI problemType(String name) {
        return UriComponentsBuilder.fromUriString(problemTypeBaseUri)
                .pathSegment(name)
                .build()
                .toUri();
    }
}
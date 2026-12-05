package cn.tolim.brainid.mgpt.support;

import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.UnauthorizedException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BindException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;

@RestControllerAdvice
public class ApiExceptionHandler {

    private static final Logger LOGGER = LoggerFactory.getLogger(ApiExceptionHandler.class);

    private final String problemTypeBaseUri;

    public ApiExceptionHandler(
            @Value("${brainid.problem.type-base-uri}") String problemTypeBaseUri) {
        this.problemTypeBaseUri = problemTypeBaseUri;
    }

    @ExceptionHandler(NotFoundException.class)
    ProblemDetail notFound(NotFoundException exception) {
        return problem(HttpStatus.NOT_FOUND, exception.getCode(), exception.getMessage(),
                problemType("not_found"));
    }

    @ExceptionHandler(UnauthorizedException.class)
    ProblemDetail unauthorized(UnauthorizedException exception) {
        return problem(HttpStatus.UNAUTHORIZED, exception.getCode(), exception.getMessage(),
                problemType("access_denied"));
    }

    @ExceptionHandler(ConflictException.class)
    ProblemDetail conflict(ConflictException exception) {
        return problem(HttpStatus.CONFLICT, exception.getCode(), exception.getMessage(),
                problemType("conflict"));
    }

    @ExceptionHandler({ValidationException.class,
            MethodArgumentNotValidException.class,
            BindException.class,
            MissingServletRequestParameterException.class,
            MethodArgumentTypeMismatchException.class,
            ConstraintViolationException.class,
            HttpMessageNotReadableException.class})
    ProblemDetail badRequest(Exception exception) {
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
        return problem(HttpStatus.BAD_REQUEST, code, detail,
                problemType("validation_failed"));
    }

    @ExceptionHandler(ResponseStatusException.class)
    ProblemDetail responseStatus(ResponseStatusException exception) {
        HttpStatus status = HttpStatus.valueOf(exception.getStatusCode().value());
        String code = status == HttpStatus.UNAUTHORIZED
                ? "UNAUTHORIZED" : status == HttpStatus.NOT_IMPLEMENTED
                ? String.valueOf(exception.getReason()) : "FORBIDDEN";
        String detail = exception.getReason() == null
                ? status.getReasonPhrase() : exception.getReason();
        return problem(status, code, detail,
                problemType("access_denied"));
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    ProblemDetail methodNotAllowed(HttpRequestMethodNotSupportedException exception) {
        return problem(HttpStatus.METHOD_NOT_ALLOWED, "METHOD_NOT_ALLOWED",
                "Request method is not supported", problemType("method_not_allowed"));
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    ProblemDetail uploadTooLarge(MaxUploadSizeExceededException exception) {
        return problem(HttpStatus.BAD_REQUEST, "UPLOAD_FILE_TOO_LARGE",
                "The uploaded file exceeds the maximum allowed size",
                problemType("validation_failed"));
    }

    @ExceptionHandler(Exception.class)
    ProblemDetail unexpected(Exception exception) {
        String traceId = MDC.get(RequestTraceFilter.TRACE_ID);
        LOGGER.error("Unhandled management API failure, traceId={}", traceId, exception);
        ProblemDetail problem = ProblemDetail.forStatus(HttpStatus.INTERNAL_SERVER_ERROR);
        problem.setType(problemType("internal_error"));
        problem.setTitle("Internal server error");
        problem.setProperty("code", "INTERNAL_ERROR");
        problem.setProperty("traceId", traceId);
        return problem;
    }

    private ProblemDetail problem(HttpStatus status, String code, String detail, URI type) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setType(type);
        problem.setTitle(status.getReasonPhrase());
        problem.setProperty("code", code);
        problem.setProperty("traceId", MDC.get(RequestTraceFilter.TRACE_ID));
        LOGGER.info("Management API rejected request, code={}, traceId={}",
                code, MDC.get(RequestTraceFilter.TRACE_ID));
        return problem;
    }

    private URI problemType(String name) {
        return UriComponentsBuilder.fromUriString(problemTypeBaseUri)
                .pathSegment(name)
                .build()
                .toUri();
    }
}

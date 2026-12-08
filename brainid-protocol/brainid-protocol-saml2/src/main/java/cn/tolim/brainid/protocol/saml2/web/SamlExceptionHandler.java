package cn.tolim.brainid.protocol.saml2.web;

import java.util.Objects;

import cn.tolim.brainid.communal.logger.fields.LogFields;
import cn.tolim.brainid.protocol.saml2.error.SamlRequestException;
import cn.tolim.brainid.protocol.saml2.error.SamlResponderException;
import cn.tolim.brainid.protocol.saml2.response.SamlStatusResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice(assignableTypes = {SamlSsoController.class, SamlLogoutController.class})
@Order(Ordered.HIGHEST_PRECEDENCE)
public class SamlExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(SamlExceptionHandler.class);
    private static final String RESPONDER_MESSAGE = "The identity provider cannot process the request";

    private final SamlStatusResponse statusResponse;

    public SamlExceptionHandler(SamlStatusResponse statusResponse) {
        this.statusResponse = Objects.requireNonNull(statusResponse, "statusResponse must not be null");
    }

    @ExceptionHandler(SamlRequestException.class)
    public ResponseEntity<String> handleRequest(SamlRequestException exception) {
        log.info("saml request rejected {}", LogFields.of()
                .with("code", exception.code())
                .with("status", exception.statusCode())
                .text());
        return response(HttpStatus.BAD_REQUEST, exception.statusCode(), exception.getMessage());
    }

    @ExceptionHandler(SamlResponderException.class)
    public ResponseEntity<String> handleResponder(SamlResponderException exception) {
        log.error("saml request could not be served {}", LogFields.of()
                .with("code", exception.code())
                .text(), exception);
        return response(HttpStatus.INTERNAL_SERVER_ERROR, exception.statusCode(), RESPONDER_MESSAGE);
    }

    private ResponseEntity<String> response(HttpStatus status, String statusCode, String message) {
        return ResponseEntity.status(status)
                .contentType(SamlHttpResult.XML)
                .cacheControl(CacheControl.noStore())
                .body(statusResponse.render(statusCode, message));
    }
}
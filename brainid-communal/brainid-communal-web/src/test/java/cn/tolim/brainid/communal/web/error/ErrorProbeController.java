package cn.tolim.brainid.communal.web.error;

import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.ForbiddenException;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.TooManyRequestsException;
import cn.tolim.brainid.communal.core.error.UnauthorizedException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;

@RestController
@RequestMapping("/probe")
public class ErrorProbeController {

    @GetMapping("/validation")
    void validation() {
        throw new ValidationException("VALIDATION_FAILED", "name is required");
    }

    @GetMapping("/unauthorized")
    void unauthorized() {
        throw new UnauthorizedException("LOGIN_REQUIRED", "login required");
    }

    @GetMapping("/forbidden")
    void forbidden() {
        throw new ForbiddenException("ACCESS_DENIED", "access denied");
    }

    @GetMapping("/not-found")
    void notFound() {
        throw new NotFoundException("USER_NOT_FOUND", "user missing");
    }

    @GetMapping("/conflict")
    void conflict() {
        throw new ConflictException("USER_EXISTS", "duplicate user");
    }

    @GetMapping("/too-many-requests")
    void tooManyRequests() {
        throw new TooManyRequestsException("RATE_LIMITED", "too many requests");
    }

    @GetMapping("/unexpected")
    void unexpected() {
        throw new IllegalStateException("boom");
    }

    @PostMapping("/invalid-body")
    void invalidBody(@Valid @RequestBody CreateRequest request) {
    }

    @GetMapping("/required-parameter")
    void requiredParameter(@RequestParam("count") int count) {
    }

    @GetMapping("/required-header")
    void requiredHeader(@RequestHeader("X-Probe") String value) {
    }

    @GetMapping("/broken-path")
    void brokenPath(@PathVariable("id") String id) {
    }

    @GetMapping("/oversized-upload")
    void oversizedUpload() {
        throw new MaxUploadSizeExceededException(1024);
    }

    @GetMapping("/missing-part")
    void missingPart() throws MissingServletRequestPartException {
        throw new MissingServletRequestPartException("avatar");
    }

    record CreateRequest(@NotBlank String name) {
    }
}
package cn.tolim.brainid.authentication.core.verification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import cn.tolim.brainid.authentication.core.domain.AuthenticationMethod;
import cn.tolim.brainid.authentication.core.domain.AuthenticationResult;
import cn.tolim.brainid.authentication.core.service.CodeAuthentication;
import cn.tolim.brainid.authentication.core.domain.CodeChannel;
import cn.tolim.brainid.authentication.core.service.VerificationCodeFlow;
import cn.tolim.brainid.authentication.core.service.VerificationCodeSender;
import cn.tolim.brainid.communal.context.request.RequestContext;
import cn.tolim.brainid.communal.context.scope.RequestContexts;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.core.identity.account.LocalAccountRef;
import cn.tolim.brainid.core.tenant.domain.Tenant;
import cn.tolim.brainid.core.tenant.domain.TenantCode;
import cn.tolim.brainid.core.tenant.domain.TenantStatus;
import cn.tolim.brainid.core.tenant.repository.TenantRepository;
import cn.tolim.brainid.core.tenant.error.TenantDisabledException;
import cn.tolim.brainid.core.tenant.error.TenantErrorCodes;
import cn.tolim.brainid.core.tenant.error.TenantRequiredException;
import org.junit.jupiter.api.Test;

class TenantVerificationServiceTest {

    private static final RequestContext CONTEXT =
            new RequestContext("trace-1", "203.0.113.7", "actor-1", "acme");
    private static final LocalAccountRef ACCOUNT = new LocalAccountRef(1, "alice", "Alice", true);
    private static final AuthenticationResult RESULT =
            new AuthenticationResult(ACCOUNT, AuthenticationMethod.EMAIL_CODE);
    private static final Instant TIMESTAMP = Instant.parse("2026-01-01T00:00:00Z");
    private static final Tenant ACTIVE_TENANT = tenant(1, TenantStatus.ACTIVE);
    private static final Tenant DISABLED_TENANT = tenant(2, TenantStatus.DISABLED);

    private final FakeCodeAuthentication codeAuthentication =
            new FakeCodeAuthentication(Optional.of("123456"), RESULT);
    private final RecordingSender sender = new RecordingSender(CodeChannel.EMAIL);

    @Test
    void requestCodeDelegatesForActiveTenant() {
        TenantVerificationService service = serviceWith(ACTIVE_TENANT);

        RequestContexts.run(CONTEXT, () -> service.requestCode(CodeChannel.EMAIL, "User@Example.com"));

        assertThat(codeAuthentication.issueCalls).isEqualTo(1);
        assertThat(sender.subject).isEqualTo("user@example.com");
        assertThat(sender.code).isEqualTo("123456");
    }

    @Test
    void authenticateCodeDelegatesForActiveTenant() throws Exception {
        TenantVerificationService service = serviceWith(ACTIVE_TENANT);

        AuthenticationResult result = RequestContexts.call(
                CONTEXT, () -> service.authenticateCode(CodeChannel.EMAIL, "User@Example.com", "123456"));

        assertThat(result).isSameAs(RESULT);
        assertThat(codeAuthentication.authenticateCalls).isEqualTo(1);
        assertThat(codeAuthentication.authenticatedChannel).isEqualTo(CodeChannel.EMAIL);
        assertThat(codeAuthentication.authenticatedSubject).isEqualTo("User@Example.com");
        assertThat(codeAuthentication.authenticatedCode).isEqualTo("123456");
    }

    @Test
    void requireActiveTenantReturnsActiveTenant() throws Exception {
        TenantVerificationService service = serviceWith(ACTIVE_TENANT);

        Tenant tenant = RequestContexts.call(CONTEXT, service::requireActiveTenant);

        assertThat(tenant).isEqualTo(ACTIVE_TENANT);
    }

    @Test
    void requestCodeFailsForMissingTenantWithoutIssuingCode() {
        TenantVerificationService service = serviceWith();

        assertThatExceptionOfType(NotFoundException.class)
                .isThrownBy(() -> RequestContexts.run(
                        CONTEXT, () -> service.requestCode(CodeChannel.EMAIL, "user@example.com")))
                .withMessage("tenant not found: acme")
                .satisfies(exception -> assertThat(exception.getCode())
                        .isEqualTo(TenantErrorCodes.TENANT_NOT_FOUND));
        assertThat(codeAuthentication.issueCalls).isZero();
        assertThat(sender.calls).isZero();
    }

    @Test
    void authenticateCodeFailsForMissingTenantWithoutDelegating() {
        TenantVerificationService service = serviceWith();

        assertThatExceptionOfType(NotFoundException.class)
                .isThrownBy(() -> RequestContexts.run(
                        CONTEXT, () -> service.authenticateCode(CodeChannel.EMAIL, "user@example.com", "123456")))
                .withMessage("tenant not found: acme")
                .satisfies(exception -> assertThat(exception.getCode())
                        .isEqualTo(TenantErrorCodes.TENANT_NOT_FOUND));
        assertThat(codeAuthentication.authenticateCalls).isZero();
    }

    @Test
    void requestCodeFailsForDisabledTenantWithoutIssuingCode() {
        TenantVerificationService service = serviceWith(DISABLED_TENANT);

        assertThatExceptionOfType(TenantDisabledException.class)
                .isThrownBy(() -> RequestContexts.run(
                        CONTEXT, () -> service.requestCode(CodeChannel.EMAIL, "user@example.com")))
                .withMessage("tenant is disabled")
                .satisfies(exception -> assertThat(exception.getCode())
                        .isEqualTo(TenantErrorCodes.TENANT_DISABLED));
        assertThat(codeAuthentication.issueCalls).isZero();
        assertThat(sender.calls).isZero();
    }

    @Test
    void authenticateCodeFailsForDisabledTenantWithoutDelegating() {
        TenantVerificationService service = serviceWith(DISABLED_TENANT);

        assertThatExceptionOfType(TenantDisabledException.class)
                .isThrownBy(() -> RequestContexts.run(
                        CONTEXT, () -> service.authenticateCode(CodeChannel.EMAIL, "user@example.com", "123456")))
                .withMessage("tenant is disabled")
                .satisfies(exception -> assertThat(exception.getCode())
                        .isEqualTo(TenantErrorCodes.TENANT_DISABLED));
        assertThat(codeAuthentication.authenticateCalls).isZero();
    }

    @Test
    void requestCodeFailsWithoutCurrentTenant() {
        TenantVerificationService service = serviceWith(ACTIVE_TENANT);

        assertThatExceptionOfType(TenantRequiredException.class)
                .isThrownBy(() -> service.requestCode(CodeChannel.EMAIL, "user@example.com"))
                .withMessage("tenant is required")
                .satisfies(exception -> assertThat(exception.getCode())
                        .isEqualTo(TenantErrorCodes.TENANT_REQUIRED));
        assertThat(codeAuthentication.issueCalls).isZero();
    }

    @Test
    void authenticateCodeFailsWithoutCurrentTenant() {
        TenantVerificationService service = serviceWith(ACTIVE_TENANT);

        assertThatExceptionOfType(TenantRequiredException.class)
                .isThrownBy(() -> service.authenticateCode(CodeChannel.EMAIL, "user@example.com", "123456"))
                .withMessage("tenant is required")
                .satisfies(exception -> assertThat(exception.getCode())
                        .isEqualTo(TenantErrorCodes.TENANT_REQUIRED));
        assertThat(codeAuthentication.authenticateCalls).isZero();
    }

    @Test
    void failsLoudlyForInvalidTenantCodeInContext() {
        TenantVerificationService service = serviceWith(ACTIVE_TENANT);
        RequestContext invalidContext = new RequestContext("trace-1", "203.0.113.7", "actor-1", "acme corp");

        assertThatIllegalArgumentException()
                .isThrownBy(() -> RequestContexts.run(
                        invalidContext, () -> service.requestCode(CodeChannel.EMAIL, "user@example.com")))
                .withMessage("tenant code must match [a-z][a-z0-9_-]{1,63} but was acme corp");
        assertThat(codeAuthentication.issueCalls).isZero();
    }

    @Test
    void failsLoudlyForBlankTenantIdInContext() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new RequestContext("trace-1", "203.0.113.7", "actor-1", " "))
                .withMessage("tenantId must not be blank");
    }

    private TenantVerificationService serviceWith(Tenant... tenants) {
        return new TenantVerificationService(
                new FakeTenantRepository(tenants),
                new VerificationCodeFlow(codeAuthentication, List.of(sender)));
    }

    private static Tenant tenant(long id, TenantStatus status) {
        return new Tenant(id, new TenantCode("acme"), "Acme", status, TIMESTAMP, TIMESTAMP, 0);
    }

    private static final class FakeTenantRepository implements TenantRepository {

        private final List<Tenant> tenants;

        private FakeTenantRepository(Tenant... tenants) {
            this.tenants = List.of(tenants);
        }

        @Override
        public Optional<Tenant> findById(long id) {
            return tenants.stream().filter(tenant -> tenant.id() == id).findFirst();
        }

        @Override
        public Optional<Tenant> findByCode(TenantCode code) {
            return tenants.stream().filter(tenant -> tenant.code().equals(code)).findFirst();
        }

        @Override
        public Tenant create(TenantCode code, String name) {
            throw new UnsupportedOperationException("tenant verification does not create tenants");
        }

        @Override
        public Tenant update(long id, String name, TenantStatus status) {
            throw new UnsupportedOperationException("tenant verification does not update tenants");
        }

        @Override
        public java.util.Optional<cn.tolim.brainid.core.tenant.domain.TenantProfile> findProfile(long tenantId) {
            return java.util.Optional.empty();
        }

        @Override
        public cn.tolim.brainid.core.tenant.domain.TenantProfile updateProfile(
                long tenantId,
                java.util.Map<String, Object> branding,
                java.util.Map<String, Object> settings,
                java.util.Map<String, Object> quota) {
            throw new UnsupportedOperationException("tenant verification does not update profiles");
        }
    }

    private static final class FakeCodeAuthentication implements CodeAuthentication {

        private final Optional<String> issuedCode;
        private final AuthenticationResult result;
        private int issueCalls;
        private int authenticateCalls;
        private CodeChannel authenticatedChannel;
        private String authenticatedSubject;
        private String authenticatedCode;

        private FakeCodeAuthentication(Optional<String> issuedCode, AuthenticationResult result) {
            this.issuedCode = issuedCode;
            this.result = result;
        }

        @Override
        public Optional<String> issueCode(CodeChannel channel, String subject) {
            issueCalls++;
            return issuedCode;
        }

        @Override
        public AuthenticationResult authenticateCode(CodeChannel channel, String subject, String code) {
            authenticateCalls++;
            authenticatedChannel = channel;
            authenticatedSubject = subject;
            authenticatedCode = code;
            return result;
        }
    }

    private static final class RecordingSender implements VerificationCodeSender {

        private final CodeChannel channel;
        private String subject;
        private String code;
        private int calls;

        private RecordingSender(CodeChannel channel) {
            this.channel = channel;
        }

        @Override
        public CodeChannel channel() {
            return channel;
        }

        @Override
        public void send(String normalizedSubject, String code) {
            this.subject = normalizedSubject;
            this.code = code;
            this.calls++;
        }
    }
}
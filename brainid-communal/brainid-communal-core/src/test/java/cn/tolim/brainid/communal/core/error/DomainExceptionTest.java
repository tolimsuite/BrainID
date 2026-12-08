package cn.tolim.brainid.communal.core.error;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.jupiter.api.Test;

class DomainExceptionTest {

    @Test
    void exposesStableCodeAndMessage() {
        NotFoundException exception = new NotFoundException("USER_NOT_FOUND", "user missing");

        assertThat(exception.getCode()).isEqualTo("USER_NOT_FOUND");
        assertThat(exception.getMessage()).isEqualTo("user missing");
    }

    @Test
    void keepsTheWrappedCause() {
        IllegalStateException cause = new IllegalStateException("storage unavailable");
        ConflictException exception = new ConflictException("USER_EXISTS", "duplicate", cause);

        assertThat(exception.getCause()).isSameAs(cause);
    }

    @Test
    void concreteTypesAreDomainExceptions() {
        assertThat(new UnauthorizedException("LOGIN_REQUIRED", "login required")).isInstanceOf(DomainException.class);
        assertThat(new ForbiddenException("ACCESS_DENIED", "access denied")).isInstanceOf(DomainException.class);
        assertThat(new ValidationException("INVALID_INPUT", "bad input")).isInstanceOf(DomainException.class);
        assertThat(new NotFoundException("USER_NOT_FOUND", "user missing")).isInstanceOf(DomainException.class);
        assertThat(new ConflictException("USER_EXISTS", "duplicate")).isInstanceOf(DomainException.class);
    }

    @Test
    void rejectsCodeThatIsNotUpperSnakeCase() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new NotFoundException("user_not_found", "user missing"))
                .withMessage("code must be UPPER_SNAKE_CASE: user_not_found");
    }

    @Test
    void rejectsMissingCode() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new ValidationException(null, "bad input"))
                .withMessage("code must be UPPER_SNAKE_CASE: null");
    }

    @Test
    void acceptsDigitsInsideCode() {
        NotFoundException exception = new NotFoundException("AUTH2_FACTOR_NOT_FOUND", "missing");

        assertThat(exception.getCode()).isEqualTo("AUTH2_FACTOR_NOT_FOUND");
    }

    @Test
    void rejectsTrailingOrRepeatedSeparators() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new NotFoundException("USER_", "missing"))
                .withMessage("code must be UPPER_SNAKE_CASE: USER_");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new NotFoundException("USER__FOUND", "missing"))
                .withMessage("code must be UPPER_SNAKE_CASE: USER__FOUND");
    }
}
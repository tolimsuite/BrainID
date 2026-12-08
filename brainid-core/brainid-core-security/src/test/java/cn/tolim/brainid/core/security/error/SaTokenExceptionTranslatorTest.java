package cn.tolim.brainid.core.security.error;

import static org.assertj.core.api.Assertions.assertThat;

import cn.dev33.satoken.exception.NotLoginException;
import cn.dev33.satoken.exception.NotPermissionException;
import cn.dev33.satoken.exception.NotRoleException;
import cn.dev33.satoken.exception.SaTokenException;
import cn.tolim.brainid.communal.core.error.ForbiddenException;
import cn.tolim.brainid.communal.core.error.UnauthorizedException;
import cn.tolim.brainid.core.session.error.SessionErrorCodes;
import org.junit.jupiter.api.Test;

class SaTokenExceptionTranslatorTest {

    @Test
    void mapsNotLoginToUnauthorizedLoginRequired() {
        NotLoginException saTokenException =
                new NotLoginException("not logged in", "login", NotLoginException.NOT_TOKEN);

        RuntimeException translated = SaTokenExceptionTranslator.translate(saTokenException);

        assertThat(translated).isInstanceOfSatisfying(UnauthorizedException.class, exception -> {
            assertThat(exception.getCode()).isEqualTo(SessionErrorCodes.LOGIN_REQUIRED);
            assertThat(exception.getMessage()).isEqualTo("login required");
            assertThat(exception.getCause()).isSameAs(saTokenException);
        });
    }

    @Test
    void mapsNotPermissionToForbiddenPermissionDenied() {
        NotPermissionException saTokenException = new NotPermissionException("user:write", "login");

        RuntimeException translated = SaTokenExceptionTranslator.translate(saTokenException);

        assertThat(translated).isInstanceOfSatisfying(ForbiddenException.class, exception -> {
            assertThat(exception.getCode()).isEqualTo(SecurityErrorCodes.PERMISSION_DENIED);
            assertThat(exception.getMessage()).isEqualTo("permission denied");
            assertThat(exception.getCause()).isSameAs(saTokenException);
        });
    }

    @Test
    void mapsNotRoleToForbiddenRoleDenied() {
        NotRoleException saTokenException = new NotRoleException("operator", "login");

        RuntimeException translated = SaTokenExceptionTranslator.translate(saTokenException);

        assertThat(translated).isInstanceOfSatisfying(ForbiddenException.class, exception -> {
            assertThat(exception.getCode()).isEqualTo(SecurityErrorCodes.ROLE_DENIED);
            assertThat(exception.getMessage()).isEqualTo("role denied");
            assertThat(exception.getCause()).isSameAs(saTokenException);
        });
    }

    @Test
    void returnsUnmappedSaTokenExceptionUnchanged() {
        SaTokenException saTokenException = new SaTokenException("boom");

        assertThat(SaTokenExceptionTranslator.translate(saTokenException)).isSameAs(saTokenException);
    }
}
package cn.tolim.brainid.communal.authentication.core.jwt;

import cn.tolim.brainid.communal.authentication.core.SignPrincipal;
import cn.tolim.brainid.communal.core.config.AuthJwkConfig;
import cn.tolim.brainid.communal.crypto.constant.ConstsJwt;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AuthRefreshTokenServiceTest {

    @Test
    void rotatesRefreshTokenAndRejectsReuse() throws Exception {
        AuthJwkConfig config = new AuthJwkConfig();
        config.setIssuer("https://auth.example.test/");
        config.setRefreshExpires(600);
        config.setRefreshSecret("refresh-secret-refresh-secret-refresh-secret-"
                + "refresh-secret-refresh-secret");
        RefreshTokenRegistry registry = new InMemoryRefreshTokenRegistry(600);
        AuthRefreshTokenService service = new AuthRefreshTokenService(config, registry);

        UserInfo userInfo = new UserInfo();
        userInfo.setId("user-1");
        userInfo.setUsername("alice");
        userInfo.setInstId("inst-1");
        userInfo.setLocale("zh_CN");
        SignPrincipal principal = new SignPrincipal(userInfo);
        principal.setSessionId("session-1");
        var authentication = new UsernamePasswordAuthenticationToken(
                principal, null, List.of());

        String original = service.genRefreshToken(authentication);
        String rotated = service.rotateRefreshToken(original, authentication);

        assertTrue(service.validateJwtToken(original));
        assertTrue(service.validateJwtToken(rotated));
        assertNotEquals(original, rotated);
        assertEquals("session-1", service.resolveSessionId(rotated));
        assertEquals("session-1", service.resolve(rotated).getClaim(ConstsJwt.SESSION_ID));
        assertThrows(RefreshTokenReuseException.class,
                () -> service.rotateRefreshToken(original, authentication));
    }
}

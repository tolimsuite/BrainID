package cn.tolim.brainid.sso.radius;

import cn.tolim.brainid.communal.core.constant.auth.ConstsStatus;
import org.apache.commons.lang3.StringUtils;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.nio.charset.StandardCharsets;
import java.util.List;

public final class RadiusAuthenticator {

    private final PasswordEncoder passwordEncoder;
    private final RadiusUserDirectory userDirectory;
    private final String instId;

    public RadiusAuthenticator(PasswordEncoder passwordEncoder,
                               RadiusUserDirectory userDirectory,
                               String instId) {
        this.passwordEncoder = passwordEncoder;
        this.userDirectory = userDirectory;
        this.instId = instId;
    }

    public void authenticate(String username, byte[] clearPassword) {
        String candidate = StringUtils.trimToEmpty(username);
        if (StringUtils.isEmpty(candidate)) {
            throw new BadCredentialsException("RADIUS User-Name is required");
        }
        List<RadiusUserAccount> accounts = userDirectory.findByUsername(candidate, instId);
        if (accounts.size() != 1) {
            throw new BadCredentialsException("RADIUS credentials are ambiguous");
        }
        RadiusUserAccount account = accounts.get(0);
        if (account.status() != ConstsStatus.ACTIVE
                || account.lockState() == ConstsStatus.LOCK) {
            throw new BadCredentialsException("RADIUS account is not active");
        }
        if (StringUtils.isBlank(account.encodedPassword())
                || !passwordEncoder.matches(
                        new String(clearPassword, StandardCharsets.UTF_8),
                        account.encodedPassword())) {
            throw new BadCredentialsException("RADIUS password does not match");
        }
    }
}
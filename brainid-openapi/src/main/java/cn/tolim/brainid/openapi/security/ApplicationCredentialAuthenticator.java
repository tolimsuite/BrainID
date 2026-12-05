package cn.tolim.brainid.openapi.security;

import cn.tolim.brainid.communal.core.constant.auth.ConstsStatus;
import cn.tolim.brainid.communal.crypto.CryptoFacade;
import cn.tolim.brainid.communal.crypto.password.PasswordReciprocal;
import cn.tolim.brainid.communal.data.apps.entity.Apps;
import cn.tolim.brainid.communal.data.apps.service.AppsService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Optional;

@Component
public class ApplicationCredentialAuthenticator {

    private static final Logger LOGGER =
            LoggerFactory.getLogger(ApplicationCredentialAuthenticator.class);
    private static final String BASIC_PREFIX = "Basic ";
    private static final int CREDENTIAL_SEPARATOR = ':';

    private final AppsService appsService;
    private final PasswordReciprocal passwordReciprocal;

    public ApplicationCredentialAuthenticator(AppsService appsService,
                                              PasswordReciprocal passwordReciprocal) {
        this.appsService = appsService;
        this.passwordReciprocal = passwordReciprocal;
    }

    // An absent result means the caller presented no usable application credential.
    public Optional<Apps> authenticate(String authorizationHeader) {
        ApplicationCredential credential = parse(authorizationHeader);
        if (credential == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(application(credential));
    }

    private Apps application(ApplicationCredential credential) {
        Apps application = appsService.get(credential.appId());
        if (application == null || application.getStatus() != ConstsStatus.ACTIVE) {
            return null;
        }
        String storedSecret;
        try {
            storedSecret = passwordReciprocal.decoder(application.getSecret());
        } catch (RuntimeException exception) {
            LOGGER.error("Application secret could not be decoded: appId={}",
                    credential.appId(), exception);
            return null;
        }
        if (storedSecret == null
                || !CryptoFacade.constantTimeEquals(storedSecret, credential.secret())) {
            return null;
        }
        return application;
    }

    private static ApplicationCredential parse(String header) {
        if (header == null || !header.startsWith(BASIC_PREFIX)) {
            return null;
        }
        String encoded = header.substring(BASIC_PREFIX.length()).trim();
        byte[] decoded;
        try {
            decoded = Base64.getDecoder().decode(encoded);
        } catch (IllegalArgumentException exception) {
            return null;
        }
        String value = new String(decoded, StandardCharsets.UTF_8);
        int separator = value.indexOf(CREDENTIAL_SEPARATOR);
        if (separator <= 0 || separator == value.length() - 1) {
            return null;
        }
        return new ApplicationCredential(
                value.substring(0, separator),
                value.substring(separator + 1));
    }

    private record ApplicationCredential(String appId, String secret) {
    }
}
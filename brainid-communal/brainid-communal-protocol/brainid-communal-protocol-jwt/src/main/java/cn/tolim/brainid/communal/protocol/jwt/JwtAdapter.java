package cn.tolim.brainid.communal.protocol.jwt;

import cn.tolim.brainid.communal.crypto.jwt.DefaultJwtEncryptionAndDecryptionService;
import cn.tolim.brainid.communal.crypto.jwt.DefaultJwtSigningAndValidationService;
import cn.tolim.brainid.communal.data.apps.entity.AppsJwtDetails;
import cn.tolim.brainid.communal.data.common.entity.WebConstants;
import cn.tolim.brainid.communal.protocol.authorize.endpoint.AbstractAuthorizeAdapter;
import com.nimbusds.jose.*;
import com.nimbusds.jwt.JWT;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import org.joda.time.DateTime;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.servlet.ModelAndView;

import java.security.NoSuchAlgorithmException;
import java.security.spec.InvalidKeySpecException;
import java.util.Arrays;
import java.util.Date;
import java.util.UUID;

public class JwtAdapter extends AbstractAuthorizeAdapter {
    static final Logger _logger = LoggerFactory.getLogger(JwtAdapter.class);

    AppsJwtDetails jwtDetails;

    JWT jwtToken;

    JWEObject jweObject;

    JWTClaimsSet jwtClaims;

    public JwtAdapter() {

    }

    public JwtAdapter(AppsJwtDetails jwtDetails) {
        this.jwtDetails = jwtDetails;
    }

    @Override
    public Object generateInfo() {
        DateTime currentDateTime = DateTime.now();
        Date expirationTime = currentDateTime.plusSeconds(jwtDetails.getExpires()).toDate();
        _logger.debug("expiration Time : {}", expirationTime);
        String subject = getValueByUserAttr(userInfo, jwtDetails.getSubject());
        _logger.trace("jwt subject : {}", subject);

        jwtClaims = new JWTClaimsSet.Builder()
                .issuer(jwtDetails.getIssuer())
                .subject(subject)
                .audience(Arrays.asList(jwtDetails.getId()))
                .jwtID(UUID.randomUUID().toString())
                .issueTime(currentDateTime.toDate())
                .expirationTime(expirationTime)
                .claim("email", userInfo.getWorkEmail())
                .claim("name", userInfo.getUsername())
                .claim("user_id", userInfo.getId())
                .claim("external_id", userInfo.getId())
                .claim("locale", userInfo.getLocale())
                .claim(WebConstants.ONLINE_TICKET_NAME, principal.getSessionId())
                .claim("kid", jwtDetails.getId() + "_sig")
                .claim("institution", userInfo.getInstId())
                .build();

        return jwtClaims;
    }

    @Override
    public Object sign(Object data, String signatureKey, String signature) {
        if (jwtClaims == null) {
            throw new IllegalStateException("JWT claims must be generated before signing.");
        }
        if (jwtDetails.getSignature() == null || jwtDetails.getSignature().isBlank()
                || "none".equalsIgnoreCase(jwtDetails.getSignature())) {
            throw new IllegalStateException("JWT signing algorithm must not be none.");
        }
        try {
            DefaultJwtSigningAndValidationService jwtSignerService =
                    new DefaultJwtSigningAndValidationService(
                            jwtDetails.getSignatureKey(),
                            jwtDetails.getId() + "_sig",
                            jwtDetails.getSignature()
                    );

            jwtToken = new SignedJWT(
                    new JWSHeader(jwtSignerService.getDefaultSigningAlgorithm()),
                    jwtClaims
            );
            jwtSignerService.signJwt((SignedJWT) jwtToken);
            return jwtToken;
        } catch (NoSuchAlgorithmException | InvalidKeySpecException | JOSEException e) {
            throw new IllegalStateException("JWT signing failed.", e);
        }
    }

    @Override
    public Object encrypt(Object data, String algorithmKey, String algorithm) {
        if (jwtDetails.getAlgorithm() == null || jwtDetails.getAlgorithm().isBlank()
                || "none".equalsIgnoreCase(jwtDetails.getAlgorithm())) {
            jweObject = null;
            throw new IllegalStateException(
                    "JWT encryption algorithm must be configured and must not be none.");
        }
        if (!(jwtToken instanceof SignedJWT signedJwt)) {
            throw new IllegalStateException("JWT must be signed before encryption.");
        }
        try {
            DefaultJwtEncryptionAndDecryptionService jwtEncryptionService =
                    new DefaultJwtEncryptionAndDecryptionService(
                            jwtDetails.getAlgorithmKey(),
                            jwtDetails.getId() + "_enc",
                            jwtDetails.getAlgorithm()
                    );

            JWEHeader jweHeader = new JWEHeader(
                    jwtEncryptionService.getDefaultAlgorithm(jwtDetails.getAlgorithm()),
                    jwtEncryptionService.parseEncryptionMethod(jwtDetails.getEncryptionMethod())
            );
            jweObject = new JWEObject(
                    new JWEHeader.Builder(jweHeader)
                            .contentType("JWT")
                            .build(),
                    signedJwt.getPayload());

            jwtEncryptionService.encryptJwt(jweObject);
            return jweObject;
        } catch (NoSuchAlgorithmException | InvalidKeySpecException | JOSEException e) {
            throw new IllegalStateException("JWT encryption failed.", e);
        }
    }

    @Override
    public ModelAndView authorize(ModelAndView modelAndView) {
        modelAndView.setViewName("authorize/jwt_oauth_submint");
        modelAndView.addObject("action", jwtDetails.getRedirectUri());

        modelAndView.addObject("token", serialize());
        modelAndView.addObject("jwtName", jwtDetails.getJwtName());

        modelAndView.addObject("tokenType", jwtDetails.getTokenType().toLowerCase());

        return modelAndView;
    }

    public void setJwtDetails(AppsJwtDetails jwtDetails) {
        this.jwtDetails = jwtDetails;
    }

    @Override
    public String serialize() {
        if (jweObject != null) {
            if (jweObject.getState() != JWEObject.State.ENCRYPTED
                    || jweObject.getCipherText() == null
                    || jweObject.getIV() == null
                    || jweObject.getAuthTag() == null) {
                throw new IllegalStateException("JWT encryption is incomplete.");
            }
            return jweObject.serialize();
        }
        if (!(jwtToken instanceof SignedJWT signedJwt)
                || signedJwt.getState() != SignedJWT.State.SIGNED
                || signedJwt.getSignature() == null) {
            throw new IllegalStateException("JWT must be signed before serialization.");
        }
        return signedJwt.serialize();
    }

}

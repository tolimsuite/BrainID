package cn.tolim.brainid.communal.protocol.oauth20.provider.token.store;

import cn.tolim.brainid.communal.protocol.oauth20.common.*;
import cn.tolim.brainid.communal.protocol.oauth20.common.exceptions.InvalidTokenException;
import cn.tolim.brainid.communal.protocol.oauth20.common.util.JsonParser;
import cn.tolim.brainid.communal.protocol.oauth20.common.util.JsonParserFactory;
import cn.tolim.brainid.communal.protocol.oauth20.common.util.RandomValueStringGenerator;
import cn.tolim.brainid.communal.protocol.oauth20.jwt.Jwt;
import cn.tolim.brainid.communal.protocol.oauth20.jwt.JwtHelper;
import cn.tolim.brainid.communal.protocol.oauth20.jwt.crypto.sign.*;
import cn.tolim.brainid.communal.crypto.rsa.RsaSignatureFacade;
import cn.tolim.brainid.communal.crypto.rsa.RsaSignatureFacade.RsaKeyPair;
import cn.tolim.brainid.communal.crypto.rsa.RsaSignatureFacade.RsaPublicKey;
import cn.tolim.brainid.communal.protocol.oauth20.provider.OAuth2Authentication;
import cn.tolim.brainid.communal.protocol.oauth20.provider.token.AccessTokenConverter;
import cn.tolim.brainid.communal.protocol.oauth20.provider.token.DefaultAccessTokenConverter;
import cn.tolim.brainid.communal.protocol.oauth20.provider.token.TokenEnhancer;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.util.Assert;

import java.util.Date;
import java.util.LinkedHashMap;
import java.util.Map;

public class JwtAccessTokenConverter implements TokenEnhancer, AccessTokenConverter, InitializingBean {

    public static final String TOKEN_ID = AccessTokenConverter.JTI;

    private static final Log logger = LogFactory.getLog(JwtAccessTokenConverter.class);

    private AccessTokenConverter tokenConverter = new DefaultAccessTokenConverter();

    private JsonParser objectMapper = JsonParserFactory.create();

    private String verifierKey = new RandomValueStringGenerator().generate();

    private Signer signer = new MacSigner(verifierKey);

    private String signingKey = verifierKey;

    private SignatureVerifier verifier;

    public AccessTokenConverter getAccessTokenConverter() {
        return tokenConverter;
    }

    public void setAccessTokenConverter(AccessTokenConverter tokenConverter) {
        this.tokenConverter = tokenConverter;
    }

    @Override
    public Map<String, ?> convertAccessToken(OAuth2AccessToken token, OAuth2Authentication authentication) {
        return tokenConverter.convertAccessToken(token, authentication);
    }

    @Override
    public OAuth2AccessToken extractAccessToken(String value, Map<String, ?> map) {
        return tokenConverter.extractAccessToken(value, map);
    }

    @Override
    public OAuth2Authentication extractAuthentication(Map<String, ?> map) {
        return tokenConverter.extractAuthentication(map);
    }

    public Map<String, String> getKey() {
        Map<String, String> result = new LinkedHashMap<String, String>();
        result.put("alg", signer.algorithm());
        result.put("value", verifierKey);
        return result;
    }

    public void setKeyPair(String privateKeyMaterial, String publicKeyMaterial) {
        RsaKeyPair keyPair = RsaSignatureFacade.readKeyPair(privateKeyMaterial);
        RsaPublicKey publicKey = RsaSignatureFacade.readPublicKey(publicKeyMaterial);
        signer = new OAuthRsaSigner(keyPair.privateKey());
        verifier = new RsaVerifier(publicKey);
        verifierKey = RsaSignatureFacade.publicKeyPem(publicKey);
    }

    public void setSigningKey(String key) {
        Assert.hasText(key, "key must not be empty");
        key = key.trim();

        this.signingKey = key;

        if (isPemKeyMaterial(key)) {
            RsaKeyPair keyPair;
            try {
                keyPair = RsaSignatureFacade.readKeyPair(key);
            } catch (IllegalArgumentException e) {
                throw new IllegalArgumentException(
                        "RSA signing key must be a private key in PEM format", e);
            }
            signer = new OAuthRsaSigner(keyPair.privateKey());
            verifierKey = RsaSignatureFacade.publicKeyPem(keyPair.publicKey());
            verifier = new RsaVerifier(keyPair.publicKey());
            logger.info("Configured with RSA signing key");
        } else {
            this.verifierKey = key;
            signer = new MacSigner(key);
        }
    }

    private boolean isPemKeyMaterial(String key) {
        return key.startsWith("-----BEGIN");
    }

    public boolean isPublic() {
        return signer instanceof OAuthRsaSigner;
    }

    public void setVerifierKey(String key) {
        this.verifierKey = key;
        try {
            RsaSignatureFacade.readPrivateKey(key);
        } catch (IllegalArgumentException expected) {
            verifier = new RsaVerifier(key);
            return;
        }
        throw new IllegalArgumentException("Private key cannot be set as verifierKey property");
    }

    @Override
    public OAuth2AccessToken enhance(OAuth2AccessToken accessToken, OAuth2Authentication authentication) {
        DefaultOAuth2AccessToken result = new DefaultOAuth2AccessToken(accessToken);
        Map<String, Object> info = new LinkedHashMap<String, Object>(accessToken.getAdditionalInformation());
        String tokenId = result.getValue();
        if (!info.containsKey(TOKEN_ID)) {
            info.put(TOKEN_ID, tokenId);
        }
        result.setAdditionalInformation(info);
        result.setValue(encode(result, authentication));
        OAuth2RefreshToken refreshToken = result.getRefreshToken();
        if (refreshToken != null) {
            DefaultOAuth2AccessToken encodedRefreshToken = new DefaultOAuth2AccessToken(accessToken);
            encodedRefreshToken.setValue(refreshToken.getValue());
            Map<String, Object> refreshTokenInfo = new LinkedHashMap<String, Object>(
                    accessToken.getAdditionalInformation());
            refreshTokenInfo.put(TOKEN_ID, encodedRefreshToken.getValue());
            encodedRefreshToken.setAdditionalInformation(refreshTokenInfo);
            DefaultOAuth2RefreshToken token = new DefaultOAuth2RefreshToken(
                    encode(encodedRefreshToken, authentication));
            if (refreshToken instanceof ExpiringOAuth2RefreshToken) {
                Date expiration = ((ExpiringOAuth2RefreshToken) refreshToken).getExpiration();
                encodedRefreshToken.setExpiration(expiration);
                token = new DefaultExpiringOAuth2RefreshToken(encode(encodedRefreshToken, authentication), expiration);
            }
            result.setRefreshToken(token);
        }
        return result;
    }

    protected String encode(OAuth2AccessToken accessToken, OAuth2Authentication authentication) {
        String content;
        try {
            content = objectMapper.formatMap(tokenConverter.convertAccessToken(accessToken, authentication));
        } catch (Exception e) {
            throw new IllegalStateException("Cannot convert access token to JSON", e);
        }
        String token = JwtHelper.encode(content, signer).getEncoded();
        return token;
    }

    protected Map<String, Object> decode(String token) {
        try {
            Jwt jwt = JwtHelper.decodeAndVerify(token, verifier);
            String content = jwt.getClaims();
            Map<String, Object> map = objectMapper.parseMap(content);
            if (map.containsKey(EXP) && map.get(EXP) instanceof Integer) {
                Integer intValue = (Integer) map.get(EXP);
                map.put(EXP, Integer.toUnsignedLong(intValue));
            }
            return map;
        } catch (Exception e) {
            throw new InvalidTokenException("Cannot convert access token to JSON", e);
        }
    }

    @Override
    public void afterPropertiesSet() throws Exception {
        if (signer instanceof OAuthRsaSigner) {
            RsaVerifier verifier = new RsaVerifier(verifierKey);
            byte[] test = "test".getBytes();
            try {
                verifier.verify(test, signer.sign(test));
                logger.info("Signing and verification RSA keys match");
            } catch (InvalidSignatureException e) {
                throw new IllegalStateException(
                        "RSA signing and verification keys do not match", e);
            }
            this.verifier = verifier;
        } else {
            Assert.state(this.signingKey == this.verifierKey,
                    "For MAC signing you do not need to specify the verifier key separately, and if you do it must match the signing key");
            this.verifier = new MacSigner(verifierKey);
        }
    }
}

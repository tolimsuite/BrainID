package cn.tolim.brainid.communal.crypto.jose;

import cn.tolim.brainid.communal.crypto.rsa.RSAUtils;
import com.google.common.io.CharStreams;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParser;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.jwk.JWK;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.Resource;
import org.springframework.core.io.FileSystemResource;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.security.PublicKey;
import java.text.ParseException;
import java.util.List;

public class JWKSetKeyStore {
    private static final Logger _logger = LoggerFactory.getLogger(JWKSetKeyStore.class);
    private static final String EXTERNAL_JWKS_LOCATION = "BRAINID_JWKS_LOCATION";
    private JWKSet jwkSet;

    private Resource location;

    public JWKSetKeyStore() {

    }

    public JWKSetKeyStore(JWKSet jwkSet) {
        this.jwkSet = jwkSet;
        initializeJwkSet();
    }

    public JWKSetKeyStore(String jwkSetJsonString) {
        try {
            this.jwkSet = JWKSet.parse(jwkSetJsonString);
        } catch (ParseException e) {
            _logger.error("ParseException", e);
        }
        initializeJwkSet();
    }

    private void initializeJwkSet() {

        if (jwkSet == null) {
            Resource source = externalLocation();
            if (source == null) {
                source = location;
            }
            if (source != null) {

                if (source.exists() && source.isReadable()) {

                    try {
                        _logger.debug("JWK location " + source.getURL());
                        String s = CharStreams
                                .toString(new InputStreamReader(
                                        source.getInputStream(), StandardCharsets.UTF_8));

                        jwkSet = JWKSet.parse(s);
                    } catch (IOException e) {
                        throw new IllegalArgumentException(
                                "Key Set resource could not be read: " + source);
                    } catch (ParseException e) {
                        throw new IllegalArgumentException(
                                "Key Set resource could not be parsed: " + source);
                    }

                } else {
                    throw new IllegalArgumentException(
                            "Key Set resource could not be read: " + source);
                }

            } else {
                throw new IllegalArgumentException(
                        "Key store must be initialized with at least one of a jwkSet or a location.");
            }
        }
        if (jwkSet.getKeys().isEmpty()) {
            throw new IllegalArgumentException(
                    "JWK set contains no keys; configure BRAINID_JWKS_LOCATION");
        }
    }

    private Resource externalLocation() {
        String path = System.getenv(EXTERNAL_JWKS_LOCATION);
        if (StringUtils.isBlank(path)) {
            return null;
        }
        FileSystemResource resource = new FileSystemResource(path);
        if (!resource.exists() || !resource.isReadable()) {
            throw new IllegalStateException(
                    EXTERNAL_JWKS_LOCATION + " does not point to a readable JWK set");
        }
        return resource;
    }

    public JWKSet getJwkSet() {
        return jwkSet;
    }

    public void setJwkSet(JWKSet jwkSet) {
        this.jwkSet = jwkSet;
        initializeJwkSet();
    }

    public Resource getLocation() {
        return location;
    }

    public void setLocation(Resource location) {
        this.location = location;

        initializeJwkSet();
    }

    public List<JWK> getKeys() {
        if (jwkSet == null) {
            initializeJwkSet();
        }
        return jwkSet.getKeys();
    }

    public String toString(String mediaType) {
        StringBuffer metaDataString = new StringBuffer("");
        if ("RSA".equalsIgnoreCase(jwkSet.getKeys().get(0).getKeyType().getValue())) {

            if (StringUtils.isNotBlank(mediaType) && "XML".equalsIgnoreCase(mediaType)) {

                metaDataString.append("<RSAKeyValue>").append("\n");
                for (JWK jwk : jwkSet.getKeys()) {
                    RSAKey rsaKey = jwk.toRSAKey();
                    PublicKey publicKey;
                    try {
                        publicKey = rsaKey.toPublicKey();
                        metaDataString.append("<Modulus>").append("\n");
                        metaDataString.append(RSAUtils.getPublicKeyPEM(publicKey.getEncoded()));
                        metaDataString.append("</Modulus>").append("\n");
                        metaDataString.append("<Algorithm>");
                        metaDataString.append(rsaKey.getAlgorithm());
                        metaDataString.append("</Algorithm>").append("\n");

                        metaDataString.append("<KeyID>");
                        metaDataString.append(rsaKey.getKeyID());
                        metaDataString.append("</KeyID>").append("\n");

                        metaDataString.append("<KeyType>");
                        metaDataString.append(rsaKey.getKeyType());
                        metaDataString.append("</KeyType>").append("\n");

                        metaDataString.append("<Format>");
                        metaDataString.append(publicKey.getFormat());
                        metaDataString.append("</Format>");

                        metaDataString.append("<PublicExponent>");
                        metaDataString.append(rsaKey.getPublicExponent());
                        metaDataString.append("</PublicExponent>").append("\n");
                    } catch (JOSEException e) {
                        _logger.error("JOSEException ", mediaType);
                    }
                }
                metaDataString.append("</RSAKeyValue>");

            } else {
                metaDataString.append(format(jwkSet.toPublicJWKSet().toString()));
            }
        } else {
            metaDataString.append("RSA Only");
        }
        return metaDataString.toString();
    }

    public String format(String jsonString) {
        Gson gson = new GsonBuilder().setPrettyPrinting().create();
        return gson.toJson(JsonParser.parseString(jsonString));
    }
}

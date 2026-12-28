package cn.tolim.brainid.oapi.sdk.crypto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import cn.tolim.brainid.oapi.sdk.error.InvalidToken;
import cn.tolim.brainid.oapi.sdk.testsupport.TestSupport;
import java.io.ByteArrayOutputStream;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.interfaces.RSAPrivateCrtKey;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.util.Base64;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;

class PemSupportTest {
    @Test
    void parsesCertificatePkcs8Pkcs1PublicKeyAndJwk() {
        KeyPair keyPair = TestSupport.rsaKeyPair();
        RSAPrivateCrtKey crt = (RSAPrivateCrtKey) keyPair.getPrivate();
        RSAPublicKey publicKey = (RSAPublicKey) keyPair.getPublic();

        String pkcs8Pem = pem("PRIVATE KEY", keyPair.getPrivate().getEncoded());
        RSAPrivateKey parsedPkcs8 = PemSupport.parseRsaPrivateKey(pkcs8Pem);
        assertEquals(crt.getModulus(), parsedPkcs8.getModulus());

        String pkcs1Pem = "-----BEGIN RSA PRIVATE KEY-----\n"
                + Base64.getMimeEncoder(64, "\n".getBytes(StandardCharsets.US_ASCII))
                .encodeToString(pkcs1Der(crt))
                + "\n-----END RSA PRIVATE KEY-----\n";
        RSAPrivateKey parsedPkcs1 = PemSupport.parseRsaPrivateKey(pkcs1Pem);
        assertEquals(crt.getModulus(), parsedPkcs1.getModulus());
        assertEquals(crt.getPrivateExponent(), parsedPkcs1.getPrivateExponent());

        String publicPem = pem("PUBLIC KEY", publicKey.getEncoded());
        assertEquals(publicKey.getModulus(), PemSupport.parseRsaPublicKey(publicPem).getModulus());
        String jwk = Json.stringify(TestSupport.jwk("k1", publicKey));
        assertEquals(publicKey.getModulus(), PemSupport.parseRsaPublicKey(jwk).getModulus());
        String jwks = Json.stringify(TestSupport.jwks("k1", publicKey));
        assertEquals(publicKey.getModulus(), PemSupport.parseRsaPublicKey(jwks).getModulus());

        assertThrows(IllegalArgumentException.class, () -> PemSupport.parseRsaPrivateKey("bad"));
        assertThrows(IllegalArgumentException.class, () -> PemSupport.parseRsaPublicKey("bad"));
        assertThrows(IllegalArgumentException.class, () -> PemSupport.parseCertificate("bad"));
    }

    @Test
    void parsesSharedFixtureCertificateAndKeys() {
        Assumptions.assumeTrue(TestSupport.fixturesAvailable(), "shared fixtures unavailable");
        String certPem = TestSupport.readFixture("saml-test-cert.pem");
        String keyPem = TestSupport.readFixture("saml-test-key.pem");
        assertNotNull(PemSupport.parseCertificate(certPem));
        RSAPrivateKey privateKey = PemSupport.parseRsaPrivateKey(keyPem);
        RSAPublicKey certKey = PemSupport.parseRsaPublicKey(certPem);
        assertEquals(certKey.getModulus(), privateKey.getModulus());
        assertNotNull(PemSupport.parseCertificate(TestSupport.readFixture("saml-test-cert.b64")));
    }

    @Test
    void secureXmlParsingRejectsDoctypeAndDuplicateIds() {
        assertThrows(XmlSecurity.XmlException.class, () -> XmlSecurity.parseXml(
                "<!DOCTYPE x [<!ENTITY e SYSTEM \"file:///etc/passwd\">]><root>&e;</root>"));
        Document document = XmlSecurity.parseXml("<root><a ID=\"x\"/><b ID=\"x\"/></root>");
        assertThrows(InvalidToken.class, () -> XmlSecurity.assertUniqueIds(document));
        Document clean = XmlSecurity.parseXml("<root><a ID=\"x\"/><b ID=\"y\"/></root>");
        XmlSecurity.assertUniqueIds(clean);
        String canonical = XmlSecurity.exclusiveCanonicalize(
                clean.getDocumentElement(), null, java.util.List.of(), false);
        assertTrue(canonical.contains("ID=\"x\""));
    }

    private static String pem(String type, byte[] der) {
        return "-----BEGIN " + type + "-----\n"
                + Base64.getMimeEncoder(64, "\n".getBytes(StandardCharsets.US_ASCII)).encodeToString(der)
                + "\n-----END " + type + "-----\n";
    }

    private static byte[] pkcs1Der(RSAPrivateCrtKey key) {
        ByteArrayOutputStream content = new ByteArrayOutputStream();
        write(content, derInteger(BigInteger.ZERO));
        write(content, derInteger(key.getModulus()));
        write(content, derInteger(key.getPublicExponent()));
        write(content, derInteger(key.getPrivateExponent()));
        write(content, derInteger(key.getPrimeP()));
        write(content, derInteger(key.getPrimeQ()));
        write(content, derInteger(key.getPrimeExponentP()));
        write(content, derInteger(key.getPrimeExponentQ()));
        write(content, derInteger(key.getCrtCoefficient()));
        byte[] body = content.toByteArray();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write(0x30);
        writeDerLength(out, body.length);
        out.writeBytes(body);
        return out.toByteArray();
    }

    private static void write(ByteArrayOutputStream out, byte[] bytes) {
        out.writeBytes(bytes);
    }

    private static byte[] derInteger(BigInteger value) {
        byte[] bytes = value.toByteArray();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write(0x02);
        writeDerLength(out, bytes.length);
        out.writeBytes(bytes);
        return out.toByteArray();
    }

    private static void writeDerLength(ByteArrayOutputStream out, int length) {
        if (length < 0x80) {
            out.write(length);
        } else if (length <= 0xff) {
            out.write(0x81);
            out.write(length);
        } else {
            out.write(0x82);
            out.write((length >> 8) & 0xff);
            out.write(length & 0xff);
        }
    }
}

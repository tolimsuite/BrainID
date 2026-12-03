package cn.tolim.brainid.communal.crypto.cert;

import cn.tolim.brainid.communal.crypto.CryptoFacade;
import cn.tolim.brainid.communal.crypto.CryptoUnavailableException;

import javax.security.auth.x500.X500Principal;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.security.cert.Certificate;
import java.security.cert.CertificateEncodingException;
import java.security.cert.CertificateException;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.Locale;

public final class X509CertUtils {

    public static final String PKCS7_ENCODING = "PKCS7";

    public static final String PKIPATH_ENCODING = "PkiPath";

    public static final String OPENSSL_PEM_ENCODING = "OpenSSL_PEM";

    public static final String X509_CERT_TYPE = "X.509";

    private X509CertUtils() {
    }

    public static X509Certificate loadCertFromPEM(String strPEM) {
        if (strPEM == null || strPEM.isBlank()) {
            throw new IllegalArgumentException("PEM certificate must not be blank");
        }
        String encoded = strPEM
                .replace("-----BEGIN CERTIFICATE-----", "")
                .replace("-----END CERTIFICATE-----", "")
                .replaceAll("\\s", "");
        try {
            return loadCertFromB64Encoded(encoded);
        } catch (Exception e) {
            throw new IllegalArgumentException("Unable to parse PEM certificate", e);
        }
    }

    public static X509Certificate loadCertFromReader(Reader reader) {
        if (reader == null) {
            throw new IllegalArgumentException("Certificate reader must not be null");
        }
        try {
            StringBuilder content = new StringBuilder();
            char[] buffer = new char[4096];
            int read;
            while ((read = reader.read(buffer)) != -1) {
                content.append(buffer, 0, read);
            }
            return loadCertFromPEM(content.toString());
        } catch (IOException e) {
            throw new IllegalArgumentException("Unable to read certificate", e);
        }
    }

    public static X509Certificate loadCertFromB64Encoded(String certB64Encoded)
            throws Exception {
        if (certB64Encoded == null || certB64Encoded.isBlank()) {
            throw new IllegalArgumentException("Base64 certificate must not be blank");
        }
        byte[] encoded = Base64.getMimeDecoder().decode(
                certB64Encoded.replaceAll("\\s", ""));
        return loadCert(encoded);
    }

    public static X509Certificate loadCertFromInputStream(InputStream inputStream)
            throws Exception {
        if (inputStream == null) {
            throw new IllegalArgumentException("Certificate input stream must not be null");
        }
        Certificate certificate = CertificateFactory.getInstance(X509_CERT_TYPE)
                .generateCertificate(inputStream);
        return convertCertificate(certificate);
    }

    public static X509Certificate loadCert(byte[] encoded) {
        if (encoded == null || encoded.length == 0) {
            throw new IllegalArgumentException("Certificate bytes must not be empty");
        }
        try (ByteArrayInputStream copy = new ByteArrayInputStream(encoded)) {
            Certificate certificate = CertificateFactory.getInstance(X509_CERT_TYPE)
                    .generateCertificate(copy);
            return convertCertificate(certificate);
        } catch (Exception e) {
            throw new IllegalArgumentException("Unable to parse X.509 certificate", e);
        }
    }

    public static X509Certificate[] convertCertificates(Certificate[] certsIn)
            throws CryptoException {
        if (certsIn == null) {
            throw new CryptoException("Certificate array must not be null");
        }
        X509Certificate[] certificates = new X509Certificate[certsIn.length];
        for (int i = 0; i < certsIn.length; i++) {
            certificates[i] = convertCertificate(certsIn[i]);
        }
        return certificates;
    }

    public static X509Certificate convertCertificate(Certificate certIn)
            throws CryptoException {
        if (certIn instanceof X509Certificate certificate) {
            return certificate;
        }
        throw new CryptoException("Certificate is not an X.509 certificate");
    }

    public static X509Certificate[] orderX509CertChain(X509Certificate[] certs) {
        if (certs == null) {
            throw new IllegalArgumentException("Certificate chain must not be null");
        }
        if (certs.length <= 1) {
            return certs.clone();
        }
        List<X509Certificate> remaining = new ArrayList<>(Arrays.asList(certs));
        List<X509Certificate> ordered = new ArrayList<>(certs.length);
        X509Certificate current = remaining.stream()
                .filter(candidate -> remaining.stream()
                        .noneMatch(other -> other != candidate
                                && other.getSubjectX500Principal()
                                .equals(candidate.getIssuerX500Principal())))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException(
                        "Certificate chain has no self-issued or root certificate"));
        ordered.add(current);
        remaining.remove(current);
        while (!remaining.isEmpty()) {
            X509Certificate issuer = current;
            current = remaining.stream()
                    .filter(candidate -> candidate.getIssuerX500Principal()
                            .equals(issuer.getSubjectX500Principal()))
                    .findFirst()
                    .orElseThrow(() -> new IllegalArgumentException(
                            "Certificate chain is incomplete at subject "
                                    + issuer.getSubjectX500Principal()));
            ordered.add(current);
            remaining.remove(current);
        }
        return ordered.toArray(X509Certificate[]::new);
    }

    public static byte[] getCertEncodedDer(X509Certificate cert) throws CryptoException {
        try {
            return cert.getEncoded();
        } catch (CertificateEncodingException e) {
            throw new CryptoException("Could not DER encode certificate.", e);
        }
    }

    public static byte[] getCertEncodedPkcs7(X509Certificate cert) throws CryptoException {
        return getCertsEncodedPkcs7(new X509Certificate[]{cert});
    }

    public static byte[] getCertsEncodedPkcs7(X509Certificate[] certs) throws CryptoException {
        return encodeCertPath(certs, PKCS7_ENCODING);
    }

    public static byte[] getCertEncodedPkiPath(X509Certificate cert) throws CryptoException {
        return getCertsEncodedPkiPath(new X509Certificate[]{cert});
    }

    public static byte[] getCertsEncodedPkiPath(X509Certificate[] certs) throws CryptoException {
        return encodeCertPath(certs, PKIPATH_ENCODING);
    }

    public static boolean verifyCertificate(X509Certificate signedCert,
                                            X509Certificate signingCert) throws CryptoException {
        if (signedCert == null || signingCert == null) {
            throw new CryptoException("Signed and signing certificates must not be null");
        }
        byte[] tbsCertificate;
        try {
            tbsCertificate = signedCert.getTBSCertificate();
        } catch (CertificateEncodingException e) {
            throw new CryptoException("Unable to encode signed certificate", e);
        }
        return CryptoFacade.verifySignature(signatureAlgorithm(signedCert),
                signingCert.getPublicKey(), tbsCertificate, signedCert.getSignature());
    }

    public static X509Certificate[] establishTrust(Object[] keyStores, X509Certificate cert)
            throws CryptoException {
        if (keyStores == null || keyStores.length == 0) {
            throw new CryptoException("At least one keystore is required");
        }
        if (cert == null) {
            throw new CryptoException("Certificate must not be null");
        }
        for (Object candidate : keyStores) {
            KeyStore store = requireStore(candidate);
            try {
                String alias = store.getCertificateAlias(cert);
                if (alias != null) {
                    Certificate[] chain = store.getCertificateChain(alias);
                    return chain == null || chain.length == 0
                            ? new X509Certificate[]{cert} : convertCertificates(chain);
                }
            } catch (GeneralSecurityException e) {
                throw new CryptoException("Unable to inspect keystore trust entries", e);
            }
        }
        throw new CryptoException("Certificate is not trusted by the supplied keystores");
    }

    public static <K> String matchCertificate(K keyStore, X509Certificate cert)
            throws CryptoException {
        try {
            return requireStore(keyStore).getCertificateAlias(cert);
        } catch (GeneralSecurityException e) {
            throw new CryptoException("Unable to match certificate against keystore", e);
        }
    }

    public static String getCertificateAlias(X509Certificate cert) {
        X500Principal subject = cert.getSubjectX500Principal();
        X500Principal issuer = cert.getIssuerX500Principal();

        String subjectCommonName = getCommonName(subject);
        if (subjectCommonName == null) {
            return "";
        }

        String issuerCommonName = getCommonName(issuer);
        if (subject.equals(issuer) || issuerCommonName == null) {
            return subjectCommonName;
        }
        return MessageFormat.format("{0} ({1})", subjectCommonName, issuerCommonName);
    }

    public static String getSubjectName(X509Certificate cert) {
        return cert.getSubjectX500Principal().getName();
    }

    public static String getNotAfter(X509Certificate cert) {
        return cert.getNotAfter().toString();
    }

    public static String getIssuerCommonName(X509Certificate cert) {
        return getCommonName(cert.getIssuerX500Principal());
    }

    public static String getCommonName(X500Principal name) {
        if (name == null) {
            return null;
        }
        String value = name.getName();
        if (value.indexOf(',') > -1) {
            value = value.split(",")[0];
        }
        if (value.indexOf('=') > -1) {
            value = value.split("=")[1];
        }
        return value;
    }

    private static byte[] encodeCertPath(X509Certificate[] certs, String encoding)
            throws CryptoException {
        if (certs == null || certs.length == 0) {
            throw new CryptoException("Certificate array must not be empty");
        }
        try {
            return CertificateFactory.getInstance(X509_CERT_TYPE)
                    .generateCertPath(Arrays.asList(certs))
                    .getEncoded(encoding);
        } catch (CertificateException e) {
            throw new CryptoException("Unable to encode certificate path as " + encoding, e);
        }
    }

    private static String signatureAlgorithm(X509Certificate certificate) {
        String name = certificate.getSigAlgName();
        String normalized = name == null ? "" : name.trim().toUpperCase(Locale.ROOT);
        return switch (normalized) {
            case "SHA256WITHRSA", "SHA256WITHRSAENCRYPTION",
                    "1.2.840.113549.1.1.11" -> "SHA256withRSA";
            case "MD2WITHRSA", "MD5WITHRSA", "SHA1WITHRSA", "SHA-1WITHRSA",
                    "1.2.840.113549.1.1.4", "1.2.840.113549.1.1.5" ->
                    throw new CryptoUnavailableException(
                            "Certificate signature algorithm " + name + " is prohibited");
            case "SHA384WITHRSA", "SHA512WITHRSA", "SHA384WITHRSAENCRYPTION",
                    "SHA512WITHRSAENCRYPTION", "1.2.840.113549.1.1.12",
                    "1.2.840.113549.1.1.13" -> throw new CryptoUnavailableException(
                    "Certificate signature algorithm " + name
                            + " is not available through spissatus4j");
            default -> throw new CryptoUnavailableException(
                    "Unsupported certificate signature algorithm: " + name);
        };
    }

    private static KeyStore requireStore(Object keyStore) {
        if (keyStore instanceof KeyStore store) {
            return store;
        }
        throw new IllegalArgumentException("Expected a java.security.KeyStore instance");
    }
}

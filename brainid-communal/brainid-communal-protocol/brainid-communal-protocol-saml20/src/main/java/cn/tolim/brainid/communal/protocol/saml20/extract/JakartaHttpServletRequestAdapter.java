package cn.tolim.brainid.communal.protocol.saml20.extract;

import jakarta.servlet.http.HttpServletRequest;
import org.opensaml.ws.transport.http.HTTPInTransport;
import org.opensaml.ws.transport.http.HTTPTransport;
import org.opensaml.xml.security.credential.Credential;
import org.opensaml.xml.security.credential.UsageType;
import org.opensaml.xml.security.x509.BasicX509Credential;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class JakartaHttpServletRequestAdapter implements HTTPInTransport {
    private static final String X509_CERT_REQUEST_ATTRIBUTE = "jakarta.servlet.request.X509Certificate";
    private static final String LEGACY_X509_CERT_REQUEST_ATTRIBUTE = "javax.servlet.request.X509Certificate";

    private final HttpServletRequest request;
    private boolean authenticated;
    private Credential peerCredential;

    public JakartaHttpServletRequestAdapter(HttpServletRequest request) {
        this.request = request;
    }

    @Override
    public Object getAttribute(String name) {
        return request.getAttribute(name);
    }

    @Override
    public String getCharacterEncoding() {
        return request.getCharacterEncoding();
    }

    @Override
    public String getHeaderValue(String name) {
        if ("Content-Type".equalsIgnoreCase(name)) {
            return request.getContentType();
        }
        if ("Content-Length".equalsIgnoreCase(name)) {
            return Integer.toString(request.getContentLength());
        }
        return request.getHeader(name);
    }

    @Override
    public String getHTTPMethod() {
        return request.getMethod();
    }

    @Override
    public InputStream getIncomingStream() {
        try {
            return request.getInputStream();
        } catch (IOException e) {
            throw new UncheckedIOException("Unable to read the servlet request input stream", e);
        }
    }

    @Override
    public Credential getLocalCredential() {
        return null;
    }

    @Override
    public String getParameterValue(String name) {
        return request.getParameter(name);
    }

    @Override
    public List<String> getParameterValues(String name) {
        List<String> values = new ArrayList<>();
        String[] parameterValues = request.getParameterValues(name);
        if (parameterValues != null) {
            values.addAll(Arrays.asList(parameterValues));
        }
        return values;
    }

    @Override
    public String getPeerAddress() {
        return request.getRemoteAddr();
    }

    @Override
    public Credential getPeerCredential() {
        if (peerCredential == null) {
            X509Certificate[] chain = (X509Certificate[]) request.getAttribute(X509_CERT_REQUEST_ATTRIBUTE);
            if (chain == null || chain.length == 0) {
                chain = (X509Certificate[]) request.getAttribute(LEGACY_X509_CERT_REQUEST_ATTRIBUTE);
            }
            if (chain != null && chain.length > 0) {
                BasicX509Credential credential = new BasicX509Credential();
                credential.setEntityCertificate(chain[0]);
                credential.setEntityCertificateChain(Arrays.asList(chain));
                credential.setUsageType(UsageType.SIGNING);
                peerCredential = credential;
            }
        }
        return peerCredential;
    }

    @Override
    public String getPeerDomainName() {
        return request.getRemoteHost();
    }

    @Override
    public int getStatusCode() {
        return -1;
    }

    @Override
    public HTTPTransport.HTTP_VERSION getVersion() {
        return null;
    }

    public HttpServletRequest getWrappedRequest() {
        return request;
    }

    @Override
    public boolean isAuthenticated() {
        return authenticated;
    }

    @Override
    public void setAuthenticated(boolean authenticated) {
        this.authenticated = authenticated;
    }

    @Override
    public boolean isConfidential() {
        return request.isSecure();
    }

    @Override
    public void setConfidential(boolean confidential) {
    }

    @Override
    public boolean isIntegrityProtected() {
        return request.isSecure();
    }

    @Override
    public void setIntegrityProtected(boolean integrityProtected) {
    }
}

package cn.tolim.brainid.communal.authentication.provider.support.certs;

import cn.tolim.brainid.communal.authentication.provider.AbstractAuthenticationProvider;
import cn.tolim.brainid.communal.authentication.provider.support.httpheader.HttpHeaderEntryPoint;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.web.servlet.AsyncHandlerInterceptor;

import java.security.cert.X509Certificate;

public class HttpCertsEntryPoint implements AsyncHandlerInterceptor {
    private static final Logger _logger = LoggerFactory.getLogger(HttpHeaderEntryPoint.class);

    static String CERTIFICATE_ATTRIBUTE = "javax.servlet.request.X509Certificate";
    static String PEER_CERTIFICATES_ATTRIBUTE = "javax.net.ssl.peer_certificates";

    boolean enable;

    @Autowired
    @Qualifier("authenticationProvider")
    AbstractAuthenticationProvider authenticationProvider;

    public HttpCertsEntryPoint(boolean enable, AbstractAuthenticationProvider authenticationProvider) {
        super();
        this.enable = enable;
        this.authenticationProvider = authenticationProvider;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {

        if (!enable) {
            return true;
        }

        _logger.debug("Certificate Login Start ...");
        _logger.debug("Request url : " + request.getRequestURL());
        _logger.debug("Request URI : " + request.getRequestURI());
        _logger.trace("Request ContextPath : " + request.getContextPath());
        _logger.trace("Request ServletPath : " + request.getServletPath());
        _logger.trace("RequestSessionId : " + request.getRequestedSessionId());
        _logger.trace("isRequestedSessionIdValid : " + request.isRequestedSessionIdValid());
        _logger.trace("getSession : " + request.getSession(false));

        X509Certificate[] certificates = (X509Certificate[]) request.getAttribute(CERTIFICATE_ATTRIBUTE);
        if (certificates == null) {
            certificates = (X509Certificate[]) request.getAttribute(PEER_CERTIFICATES_ATTRIBUTE);
        }

        for (X509Certificate cert : certificates) {
            cert.checkValidity();
            _logger.debug("cert validated");
            _logger.debug("cert infos {}", cert.toString());
            _logger.debug("Version {}", cert.getVersion());
            _logger.debug("SerialNumber {}", cert.getSerialNumber().toString(16));
            _logger.debug("SubjectDN {}", cert.getSubjectDN());
            _logger.debug("IssuerDN {}", cert.getIssuerDN());
            _logger.debug("NotBefore {}", cert.getNotBefore());
            _logger.debug("SigAlgName {}", cert.getSigAlgName());
            byte[] sign = cert.getSignature();
            _logger.debug("Signature ");
            for (int j = 0; j < sign.length; j++) {
                _logger.debug("{} , ", sign[j]);
            }
            java.security.PublicKey pk = cert.getPublicKey();
            byte[] pkenc = pk.getEncoded();
            _logger.debug("PublicKey ");
            for (int j = 0; j < pkenc.length; j++) {
                _logger.debug("{} ,", pkenc[j]);
            }
        }
        return true;
    }

}

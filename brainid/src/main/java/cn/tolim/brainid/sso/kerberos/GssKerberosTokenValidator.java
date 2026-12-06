package cn.tolim.brainid.sso.kerberos;

import org.ietf.jgss.GSSContext;
import org.ietf.jgss.GSSCredential;
import org.ietf.jgss.GSSException;
import org.ietf.jgss.GSSManager;
import org.ietf.jgss.GSSName;
import org.ietf.jgss.Oid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.security.auth.Subject;
import javax.security.auth.kerberos.KerberosKey;
import javax.security.auth.kerberos.KerberosPrincipal;
import javax.security.auth.kerberos.KeyTab;
import java.io.File;
import java.util.concurrent.CompletionException;

public final class GssKerberosTokenValidator implements KerberosTokenValidator, AutoCloseable {

    private static final Logger _logger = LoggerFactory.getLogger(GssKerberosTokenValidator.class);
    private static final Oid SPNEGO_OID = oid("1.3.6.1.5.5.2");
    private static final Oid KRB5_PRINCIPAL_OID = oid("1.2.840.113554.1.2.2.1");

    private final boolean debug;
    private final GSSCredential acceptorCredential;

    public GssKerberosTokenValidator(KerberosProperties properties) {
        this.debug = properties.debug();
        this.acceptorCredential =
                acquireAcceptorCredential(properties.servicePrincipal(), properties.keytab());
    }

    @Override
    public KerberosPrincipalName validate(byte[] token) {
        GSSContext context = null;
        try {
            context = GSSManager.getInstance().createContext(acceptorCredential);
            context.acceptSecContext(token, 0, token.length);
            if (!context.isEstablished()) {
                throw new KerberosTicketException(
                        "The SPNEGO token did not complete the security context");
            }
            KerberosPrincipalName principal =
                    KerberosPrincipalName.parse(context.getSrcName().toString());
            if (debug) {
                _logger.debug("Accepted a Kerberos ticket from {}", principal);
            }
            return principal;
        } catch (GSSException exception) {
            throw new KerberosTicketException("The SPNEGO token could not be accepted", exception);
        } finally {
            dispose(context);
        }
    }

    @Override
    public void close() throws GSSException {
        acceptorCredential.dispose();
    }

    private static GSSCredential acquireAcceptorCredential(String servicePrincipal, String keytab) {
        try {
            KerberosPrincipal principal = new KerberosPrincipal(servicePrincipal);
            KerberosKey[] keys = KeyTab.getInstance(new File(keytab)).getKeys(principal);
            if (keys.length == 0) {
                throw new IllegalStateException("brainid.kerberos.service-principal "
                        + servicePrincipal + " has no entry in keytab " + keytab);
            }
            Subject subject = new Subject();
            subject.getPrincipals().add(principal);
            for (KerberosKey key : keys) {
                subject.getPrivateCredentials().add(key);
            }
            GSSManager manager = GSSManager.getInstance();
            GSSName acceptorName =
                    manager.createName(principal.getName(), KRB5_PRINCIPAL_OID);
            return Subject.callAs(subject, () -> manager.createCredential(acceptorName,
                    GSSCredential.INDEFINITE_LIFETIME, SPNEGO_OID, GSSCredential.ACCEPT_ONLY));
        } catch (IllegalArgumentException | GSSException | CompletionException exception) {
            throw new IllegalStateException(
                    "BrainID Kerberos acceptor credentials could not be created for "
                            + servicePrincipal + " from keytab " + keytab, exception);
        }
    }

    private static void dispose(GSSContext context) {
        if (context == null) {
            return;
        }
        try {
            context.dispose();
        } catch (GSSException exception) {
            // Releasing a context has no bearing on an accepted identity, so it must not fail the request.
            _logger.debug("Kerberos security context disposal failed: {}", exception.getMessage());
        }
    }

    private static Oid oid(String value) {
        try {
            return new Oid(value);
        } catch (GSSException exception) {
            throw new IllegalStateException("Invalid GSS OID " + value, exception);
        }
    }
}
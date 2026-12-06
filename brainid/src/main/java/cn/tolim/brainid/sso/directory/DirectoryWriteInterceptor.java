package cn.tolim.brainid.sso.directory;

import com.unboundid.ldap.listener.interceptor.InMemoryInterceptedAddResult;
import com.unboundid.ldap.listener.interceptor.InMemoryInterceptedDeleteResult;
import com.unboundid.ldap.listener.interceptor.InMemoryInterceptedExtendedRequest;
import com.unboundid.ldap.listener.interceptor.InMemoryInterceptedExtendedResult;
import com.unboundid.ldap.listener.interceptor.InMemoryInterceptedModifyDNResult;
import com.unboundid.ldap.listener.interceptor.InMemoryInterceptedModifyResult;
import com.unboundid.ldap.listener.interceptor.InMemoryOperationInterceptor;
import com.unboundid.ldap.sdk.Control;
import com.unboundid.ldap.sdk.DN;
import com.unboundid.ldap.sdk.ExtendedResult;
import com.unboundid.ldap.sdk.LDAPException;
import com.unboundid.ldap.sdk.LDAPResult;
import com.unboundid.ldap.sdk.RDN;
import com.unboundid.ldap.sdk.ResultCode;
import com.unboundid.ldap.sdk.extensions.PasswordModifyExtendedRequest;
import com.unboundid.ldap.sdk.extensions.PasswordModifyExtendedResult;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

// Writes reach the database only after the in-memory core accepted the same request, so its access checks stay authoritative.
public final class DirectoryWriteInterceptor extends InMemoryOperationInterceptor {

    private static final Logger LOGGER = LoggerFactory.getLogger(DirectoryWriteInterceptor.class);

    private final DirectoryMutationService mutationService;
    private final Runnable repair;

    public DirectoryWriteInterceptor(DirectoryMutationService mutationService, Runnable repair) {
        this.mutationService = mutationService;
        this.repair = repair;
    }

    @Override
    public void processAddResult(InMemoryInterceptedAddResult result) {
        if (!succeeded(result.getResult())) {
            return;
        }
        try {
            mutationService.add(result.getRequest().toEntry());
        } catch (LDAPException exception) {
            reject(result.getResult(), exception);
            result.setResult(errorResult(result.getResult(), exception));
        }
    }

    @Override
    public void processModifyResult(InMemoryInterceptedModifyResult result) {
        if (!succeeded(result.getResult())) {
            return;
        }
        try {
            mutationService.modify(new DN(result.getRequest().getDN()),
                    result.getRequest().getModifications());
        } catch (LDAPException exception) {
            reject(result.getResult(), exception);
            result.setResult(errorResult(result.getResult(), exception));
        }
    }

    @Override
    public void processDeleteResult(InMemoryInterceptedDeleteResult result) {
        if (!succeeded(result.getResult())) {
            return;
        }
        try {
            mutationService.delete(new DN(result.getRequest().getDN()));
        } catch (LDAPException exception) {
            reject(result.getResult(), exception);
            result.setResult(errorResult(result.getResult(), exception));
        }
    }

    @Override
    public void processModifyDNResult(InMemoryInterceptedModifyDNResult result) {
        if (!succeeded(result.getResult())) {
            return;
        }
        try {
            String newSuperior = result.getRequest().getNewSuperiorDN();
            mutationService.modifyDn(new DN(result.getRequest().getDN()),
                    new RDN(result.getRequest().getNewRDN()),
                    newSuperior == null ? null : new DN(newSuperior));
        } catch (LDAPException exception) {
            reject(result.getResult(), exception);
            result.setResult(errorResult(result.getResult(), exception));
        }
    }

    @Override
    public void processExtendedRequest(InMemoryInterceptedExtendedRequest request)
            throws LDAPException {
        if (!passwordModify(request.getRequest().getOID())) {
            return;
        }
        PasswordModifyExtendedRequest passwordModify = new PasswordModifyExtendedRequest(
                request.getRequest());
        // The self identity is only known to the connection, which the database write cannot see.
        if (StringUtils.isBlank(passwordModify.getUserIdentity())) {
            throw new LDAPException(ResultCode.UNWILLING_TO_PERFORM,
                    "The password modify request must name the target user");
        }
    }

    @Override
    public void processExtendedResult(InMemoryInterceptedExtendedResult result) {
        if (!passwordModify(result.getRequest().getOID()) || !succeeded(result.getResult())) {
            return;
        }
        try {
            PasswordModifyExtendedRequest request =
                    new PasswordModifyExtendedRequest(result.getRequest());
            PasswordModifyExtendedResult passwordResult =
                    new PasswordModifyExtendedResult(result.getResult());
            byte[] newPassword = request.getNewPasswordBytes() != null
                    ? request.getNewPasswordBytes() : passwordResult.getGeneratedPasswordBytes();
            mutationService.passwordModify(request.getUserIdentity(),
                    request.getOldPasswordBytes(), newPassword);
        } catch (LDAPException exception) {
            reject(result.getResult(), exception);
            result.setResult(new ExtendedResult(result.getResult().getMessageID(),
                    exception.getResultCode(), exception.getMessage(), null, null, null, null,
                    null));
        }
    }

    private static boolean passwordModify(String oid) {
        return PasswordModifyExtendedRequest.PASSWORD_MODIFY_REQUEST_OID.equals(oid);
    }

    private static boolean succeeded(LDAPResult result) {
        return result.getResultCode() == ResultCode.SUCCESS;
    }

    private static LDAPResult errorResult(LDAPResult result, LDAPException exception) {
        return new LDAPResult(result.getMessageID(), exception.getResultCode(),
                exception.getMessage(), null, (String[]) null, (Control[]) null);
    }

    // The in-memory entry already changed, so a database failure is repaired from the database immediately.
    private void reject(LDAPResult result, LDAPException exception) {
        LOGGER.warn("Directory write {} was rejected by the application: {}",
                result.getMessageID(), exception.getMessage());
        try {
            repair.run();
        } catch (RuntimeException repairFailure) {
            LOGGER.error("Directory repair after a rejected write failed; the scheduled refresh retries",
                    repairFailure);
        }
    }
}
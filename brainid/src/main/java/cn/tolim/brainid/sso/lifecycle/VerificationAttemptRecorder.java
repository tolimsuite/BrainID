package cn.tolim.brainid.sso.lifecycle;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class VerificationAttemptRecorder {

    private final VerificationCodeStore store;

    public VerificationAttemptRecorder(VerificationCodeStore store) {
        this.store = store;
    }

    // A failed verification rolls the caller's transaction back, so the attempt commits on its own.
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(String verificationCodeId) {
        store.incrementAttempts(verificationCodeId);
    }
}
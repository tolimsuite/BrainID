package cn.tolim.brainid.sso.lifecycle;

import java.util.Optional;

public interface VerificationCodeStore {

    void insert(VerificationCode code);

    Optional<VerificationCode> findLatestPending(String userId, VerificationChannel type,
                                                 String purpose);

    void incrementAttempts(String id);

    boolean consume(String id);
}
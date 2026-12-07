package cn.tolim.brainid.lifecycle;

import java.util.Optional;

public interface VerificationCodeStore {

    void insert(VerificationCode code);

    Optional<VerificationCode> findLatestPending(String userId, VerificationChannel type,
                                                 String purpose);

    Optional<VerificationCode> findLatestPending(String userId, VerificationChannel type,
                                                 String destination, String purpose);

    void incrementAttempts(String id);

    boolean consume(String id);
}
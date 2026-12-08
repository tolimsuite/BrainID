package cn.tolim.brainid.protocol.oauth2.support;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;

import cn.tolim.brainid.protocol.oauth2.security.LoginSession;
import cn.tolim.brainid.protocol.oauth2.security.LoginSessionResolver;

public final class RecordingLoginSessionResolver implements LoginSessionResolver {

    public static final String ALICE_SESSION = "alice-session";
    public static final String BOB_SESSION = "bob-session";

    private static final Instant AUTHENTICATED_AT = Instant.parse("2026-01-01T00:00:00Z");

    private final List<String> loggedOutTokens = new CopyOnWriteArrayList<>();

    @Override
    public Optional<LoginSession> resolve(String tokenValue) {
        return switch (tokenValue) {
            case ALICE_SESSION -> Optional.of(new LoginSession("42", AUTHENTICATED_AT));
            case BOB_SESSION -> Optional.of(new LoginSession("43", AUTHENTICATED_AT));
            default -> Optional.empty();
        };
    }

    @Override
    public void logout(String tokenValue) {
        loggedOutTokens.add(tokenValue);
    }

    public List<String> loggedOutTokens() {
        return List.copyOf(loggedOutTokens);
    }

    public void reset() {
        loggedOutTokens.clear();
    }
}
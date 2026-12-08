package cn.tolim.brainid.protocol.cas.domain;

import java.util.Optional;
import java.util.regex.Pattern;

public record CasTicketId(String value) {

    public static final String PREFIX = "ST-";

    private static final Pattern TICKET_PATTERN = Pattern.compile("ST-[A-Za-z0-9_-]{1,253}");

    public CasTicketId {
        if (value == null || !TICKET_PATTERN.matcher(value).matches()) {
            throw new IllegalArgumentException("service ticket does not match " + TICKET_PATTERN.pattern());
        }
    }

    public static Optional<CasTicketId> parse(String raw) {
        if (raw == null) {
            return Optional.empty();
        }
        String candidate = raw.strip();
        if (!TICKET_PATTERN.matcher(candidate).matches()) {
            return Optional.empty();
        }
        return Optional.of(new CasTicketId(candidate));
    }
}
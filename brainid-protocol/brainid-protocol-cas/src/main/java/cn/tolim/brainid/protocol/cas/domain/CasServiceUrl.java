package cn.tolim.brainid.protocol.cas.domain;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Objects;
import java.util.Optional;

public record CasServiceUrl(URI uri) {

    public static final int MAX_LENGTH = 2048;

    public CasServiceUrl {
        Objects.requireNonNull(uri, "uri must not be null");
        String scheme = uri.getScheme();
        boolean http = "http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme);
        if (!http || uri.getHost() == null || uri.getRawFragment() != null) {
            throw new IllegalArgumentException(
                    "service URL must be an absolute http(s) URL without a fragment: " + uri);
        }
        if (uri.toString().length() > MAX_LENGTH) {
            throw new IllegalArgumentException(
                    "service URL exceeds " + MAX_LENGTH + " characters: " + uri);
        }
    }

    public static Optional<CasServiceUrl> parse(String raw) {
        if (raw == null) {
            return Optional.empty();
        }
        String candidate = raw.strip();
        if (candidate.isEmpty() || candidate.length() > MAX_LENGTH) {
            return Optional.empty();
        }
        try {
            return Optional.of(new CasServiceUrl(new URI(candidate)));
        } catch (URISyntaxException | IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    public String withTicket(String ticket) {
        String url = uri.toString();
        String separator;
        if (uri.getRawQuery() == null) {
            separator = "?";
        } else if (uri.getRawQuery().isEmpty()) {
            separator = "";
        } else {
            separator = "&";
        }
        return url + separator + "ticket=" + ticket;
    }
}
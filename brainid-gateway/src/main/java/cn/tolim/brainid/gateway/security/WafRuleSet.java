package cn.tolim.brainid.gateway.security;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

public final class WafRuleSet {

    private static final List<Pattern> SQL_INJECTION = List.of(
            Pattern.compile("(?i)\\bunion\\b[\\s'\"+]+(?:all[\\s'\"+]+)?select\\b"),
            Pattern.compile("(?i)\\bor\\b\\s+['\"]?\\d+['\"]?\\s*=\\s*['\"]?\\d+"),
            Pattern.compile("(?i)\\bdrop\\b\\s+\\btable\\b"),
            Pattern.compile("(?i)\\binsert\\b\\s+\\binto\\b"),
            Pattern.compile("(?i)\\bdelete\\b\\s+\\bfrom\\b"),
            Pattern.compile("(?i)\\bexec\\b\\s*\\("),
            Pattern.compile("(?i)\\bxp_cmdshell\\b"),
            Pattern.compile("(?i)\\binformation_schema\\b"),
            Pattern.compile("(?i)\\b(?:sleep|benchmark)\\s*\\("));

    private static final List<Pattern> CROSS_SITE_SCRIPTING = List.of(
            Pattern.compile("(?i)<script\\b"),
            Pattern.compile("(?i)javascript:"),
            Pattern.compile("(?i)\\bon(?:error|load|click|mouseover)\\s*="),
            Pattern.compile("(?i)<iframe\\b"),
            Pattern.compile("(?i)document\\.cookie"));

    private static final List<Pattern> PATH_TRAVERSAL = List.of(
            Pattern.compile("\\.\\./"),
            Pattern.compile("\\.\\.\\\\"),
            Pattern.compile("(?i)%2e%2e%2f"),
            Pattern.compile("(?i)%2e%2e%5c"));

    private static final Pattern NULL_BYTE = Pattern.compile("(?i)%00|\\\\x00");

    private final WafProperties properties;

    private final List<Pattern> extraPatterns;

    public WafRuleSet(WafProperties properties) {
        this.properties = properties;
        List<Pattern> compiled = new ArrayList<>();
        for (String expression : properties.getExtraPatterns()) {
            compiled.add(Pattern.compile(expression));
        }
        this.extraPatterns = List.copyOf(compiled);
    }

    public Verdict inspect(String method, String path, String rawQuery, String userAgent,
                           String referer, long contentLength) {
        if ("OPTIONS".equalsIgnoreCase(method) || isExempt(path)) {
            return Verdict.allowed();
        }
        if (contentLength > properties.getMaxBodyBytes()) {
            return Verdict.blocked("BODY_TOO_LARGE");
        }
        String query = rawQuery == null ? "" : rawQuery;
        if (query.length() > properties.getMaxQueryLength()) {
            return Verdict.blocked("QUERY_TOO_LONG");
        }
        String decodedQuery = decode(query);
        String decodedPath = decode(path);
        String candidate = path + "?" + query + " " + decodedPath + "?" + decodedQuery;
        if (matches(SQL_INJECTION, candidate) || matches(extraPatterns, candidate)) {
            return Verdict.blocked("INJECTION_PATTERN");
        }
        if (matches(CROSS_SITE_SCRIPTING, candidate)) {
            return Verdict.blocked("SCRIPT_PATTERN");
        }
        if (matches(PATH_TRAVERSAL, candidate) || NULL_BYTE.matcher(candidate).find()) {
            return Verdict.blocked("PATH_TRAVERSAL");
        }
        if (exceedsHeaderLimit(userAgent) || exceedsHeaderLimit(referer)) {
            return Verdict.blocked("HEADER_TOO_LONG");
        }
        if (isBlockedUserAgent(userAgent)) {
            return Verdict.blocked("BLOCKED_USER_AGENT");
        }
        return Verdict.allowed();
    }

    private boolean isExempt(String path) {
        return path == null
                || path.startsWith("/actuator")
                || path.startsWith("/swagger-ui")
                || path.startsWith("/v3/api-docs");
    }

    private boolean exceedsHeaderLimit(String value) {
        return value != null && value.length() > properties.getMaxHeaderValueLength();
    }

    private boolean isBlockedUserAgent(String userAgent) {
        if (userAgent == null) {
            return false;
        }
        String normalized = userAgent.toLowerCase(Locale.ROOT);
        return properties.getBlockedUserAgents().stream()
                .map(agent -> agent.toLowerCase(Locale.ROOT))
                .anyMatch(normalized::contains);
    }

    private static boolean matches(List<Pattern> patterns, String candidate) {
        return patterns.stream().anyMatch(pattern -> pattern.matcher(candidate).find());
    }

    private static String decode(String value) {
        if (value == null || value.isEmpty()) {
            return "";
        }
        try {
            return URLDecoder.decode(value, StandardCharsets.UTF_8);
        } catch (IllegalArgumentException exception) {
            return value;
        }
    }

    public record Verdict(boolean blocked, String rule) {

        static Verdict allowed() {
            return new Verdict(false, null);
        }

        static Verdict blocked(String rule) {
            return new Verdict(true, rule);
        }
    }
}
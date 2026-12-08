package cn.tolim.brainid.protocol.scim.filter;

import java.util.Locale;
import java.util.Optional;

import cn.tolim.brainid.protocol.scim.domain.ScimFilterOperator;
import cn.tolim.brainid.protocol.scim.domain.ScimGroupAttribute;
import cn.tolim.brainid.protocol.scim.domain.ScimGroupFilter;
import cn.tolim.brainid.protocol.scim.domain.ScimUserAttribute;
import cn.tolim.brainid.protocol.scim.domain.ScimUserFilter;
import cn.tolim.brainid.protocol.scim.error.ScimException;

public final class ScimFilterParser {

    public static Optional<ScimUserFilter> parseUser(String filter) {
        if (filter == null || filter.isBlank()) {
            return Optional.empty();
        }
        Term term = scan(filter);
        ScimUserAttribute attribute = ScimUserAttribute.fromName(term.attribute())
                .orElseThrow(() -> ScimException.invalidFilter(
                        "unsupported filter attribute: " + term.attribute()));
        ScimFilterOperator operator = ScimFilterOperator.fromName(term.operator())
                .orElseThrow(() -> ScimException.invalidFilter(
                        "unsupported filter operator: " + term.operator()));
        String value = attribute == ScimUserAttribute.ACTIVE
                ? term.value().toLowerCase(Locale.ROOT)
                : term.value();
        return Optional.of(new ScimUserFilter(attribute, operator, value));
    }

    public static Optional<ScimGroupFilter> parseGroup(String filter) {
        if (filter == null || filter.isBlank()) {
            return Optional.empty();
        }
        Term term = scan(filter);
        ScimGroupAttribute attribute = ScimGroupAttribute.fromName(term.attribute())
                .orElseThrow(() -> ScimException.invalidFilter(
                        "unsupported filter attribute: " + term.attribute()));
        ScimFilterOperator operator = ScimFilterOperator.fromName(term.operator())
                .orElseThrow(() -> ScimException.invalidFilter(
                        "unsupported filter operator: " + term.operator()));
        return Optional.of(new ScimGroupFilter(attribute, operator, term.value()));
    }

    private static Term scan(String filter) {
        TermScanner scanner = new TermScanner(filter);
        String attribute = scanner.readToken("attribute");
        String operator = scanner.readToken("operator");
        String value = scanner.readValue();
        scanner.requireEnd();
        return new Term(attribute, operator, value);
    }

    private record Term(String attribute, String operator, String value) {
    }

    private static final class TermScanner {

        private static final String COMPLEX_SYNTAX_CHARACTERS = "()[]";

        private final String text;
        private int index;

        private TermScanner(String text) {
            this.text = text;
        }

        private String readToken(String part) {
            skipWhitespace();
            if (index >= text.length()) {
                throw ScimException.invalidFilter("filter is missing its " + part);
            }
            int start = index;
            while (index < text.length() && !Character.isWhitespace(text.charAt(index))) {
                index++;
            }
            String token = text.substring(start, index);
            if (containsComplexSyntax(token)) {
                throw ScimException.invalidFilter(
                        "unsupported filter syntax: only a single attribute comparison is supported");
            }
            return token;
        }

        private String readValue() {
            skipWhitespace();
            if (index >= text.length()) {
                throw ScimException.invalidFilter("filter is missing its value");
            }
            if (text.charAt(index) == '"') {
                return readQuoted();
            }
            return readToken("value");
        }

        private String readQuoted() {
            index++;
            StringBuilder value = new StringBuilder();
            while (index < text.length()) {
                char character = text.charAt(index++);
                if (character == '\\' && index < text.length()) {
                    value.append(text.charAt(index++));
                } else if (character == '"') {
                    return value.toString();
                } else {
                    value.append(character);
                }
            }
            throw ScimException.invalidFilter("filter value has an unterminated string literal");
        }

        private void requireEnd() {
            skipWhitespace();
            if (index < text.length()) {
                throw ScimException.invalidFilter(
                        "unsupported filter syntax: only a single attribute comparison is supported");
            }
        }

        private void skipWhitespace() {
            while (index < text.length() && Character.isWhitespace(text.charAt(index))) {
                index++;
            }
        }

        private static boolean containsComplexSyntax(String token) {
            return token.chars().anyMatch(character -> COMPLEX_SYNTAX_CHARACTERS.indexOf(character) >= 0);
        }
    }

    private ScimFilterParser() {
    }
}
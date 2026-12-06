package cn.tolim.brainid.communal.data.authorization;

import cn.tolim.brainid.communal.core.error.ValidationException;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class PolicyModelValidator {

    public static final int MAX_MODEL_TEXT_LENGTH = 8192;

    private static final String CODE = "POLICY_MODEL_INVALID";

    private static final String REQUEST_SECTION = "[request_definition]";

    private static final String POLICY_SECTION = "[policy_definition]";

    private static final String ROLE_SECTION = "[role_definition]";

    private static final String EFFECT_SECTION = "[policy_effect]";

    private static final String MATCHERS_SECTION = "[matchers]";

    private static final Set<String> SECTIONS = Set.of(REQUEST_SECTION, POLICY_SECTION,
            ROLE_SECTION, EFFECT_SECTION, MATCHERS_SECTION);

    private static final List<String> REQUEST_FIELDS = List.of("sub", "obj", "act");

    private static final List<String> POLICY_FIELDS = List.of("sub", "obj", "act", "eft");

    private static final Set<String> MATCHABLE_FIELDS = Set.of("sub", "obj", "act");

    private static final String EFFECT_TEXT = "some(where (p.eft == allow))";

    private static final String NORMALIZED_EFFECT = "some(where(p.eft==allow))";

    private PolicyModelValidator() {
    }

    public static PolicyModelDefinition validate(String modelText) {
        if (modelText == null || modelText.isBlank()) {
            throw invalid("Policy model text is required");
        }
        if (modelText.length() > MAX_MODEL_TEXT_LENGTH) {
            throw invalid("Policy model text must not exceed " + MAX_MODEL_TEXT_LENGTH
                    + " characters");
        }
        Map<String, Map<String, String>> sections = readSections(modelText);

        Map<String, String> request = requireSection(sections, REQUEST_SECTION);
        requireOnlyKeys(request, Set.of("r"), REQUEST_SECTION);
        requireFields(REQUEST_SECTION, "r", request.get("r"), REQUEST_FIELDS);

        Map<String, String> policy = requireSection(sections, POLICY_SECTION);
        requireOnlyKeys(policy, Set.of("p", "p2"), POLICY_SECTION);
        List<String> primaryFields = requirePolicyFields(policy, "p", true);
        List<String> secondaryFields = requirePolicyFields(policy, "p2", false);
        List<String> policyTypes = new ArrayList<>();
        Map<String, List<String>> declaredPolicies = new LinkedHashMap<>();
        policyTypes.add("p");
        declaredPolicies.put("p", primaryFields);
        if (secondaryFields != null) {
            policyTypes.add("p2");
            declaredPolicies.put("p2", secondaryFields);
        }

        boolean grouping = requireRoleDefinition(sections.get(ROLE_SECTION));

        Map<String, String> effect = requireSection(sections, EFFECT_SECTION);
        requireOnlyKeys(effect, Set.of("e"), EFFECT_SECTION);
        if (!NORMALIZED_EFFECT.equals(normalizeWhitespace(effect.get("e")))) {
            throw invalid("Policy effect must be " + EFFECT_TEXT + ": " + effect.get("e"));
        }

        Map<String, String> matchers = requireSection(sections, MATCHERS_SECTION);
        requireOnlyKeys(matchers, Set.of("m"), MATCHERS_SECTION);
        PolicyModelDefinition.Matcher matcher =
                new MatcherParser(matchers.get("m"), declaredPolicies, grouping).parse();

        return new PolicyModelDefinition(List.copyOf(policyTypes), grouping, matcher);
    }

    public static void requireValid(String modelText) {
        validate(modelText);
    }

    private static Map<String, Map<String, String>> readSections(String modelText) {
        Map<String, Map<String, String>> sections = new LinkedHashMap<>();
        String current = null;
        for (String rawLine : modelText.split("\\R")) {
            String line = rawLine.trim();
            if (line.isEmpty() || line.startsWith("#")) {
                continue;
            }
            if (line.startsWith("[")) {
                if (!line.endsWith("]") || !SECTIONS.contains(line)) {
                    throw invalid("Unsupported policy model section: " + line);
                }
                current = line;
                sections.computeIfAbsent(current, name -> new LinkedHashMap<>());
                continue;
            }
            if (current == null) {
                throw invalid("Policy model content must follow a section header: " + line);
            }
            int separator = line.indexOf('=');
            if (separator < 1) {
                throw invalid("Policy model entry must use key = value: " + line);
            }
            String key = line.substring(0, separator).trim();
            String value = line.substring(separator + 1).trim();
            if (key.isEmpty() || value.isEmpty()) {
                throw invalid("Policy model entry must use key = value: " + line);
            }
            if (sections.get(current).putIfAbsent(key, value) != null) {
                throw invalid("Duplicate policy model key " + key + " in " + current);
            }
        }
        return sections;
    }

    private static Map<String, String> requireSection(
            Map<String, Map<String, String>> sections, String name) {
        Map<String, String> section = sections.get(name);
        if (section == null) {
            throw invalid("Policy model must declare " + name);
        }
        return section;
    }

    private static void requireOnlyKeys(Map<String, String> section, Set<String> allowed,
                                        String name) {
        for (String key : section.keySet()) {
            if (!allowed.contains(key)) {
                throw invalid("Unsupported policy model key " + key + " in " + name);
            }
        }
    }

    private static List<String> requireFields(String section, String key, String value,
                                              List<String> expected) {
        List<String> fields = splitFields(section, value);
        if (!fields.equals(expected)) {
            throw invalid(section + " " + key + " must be "
                    + String.join(", ", expected) + ": " + value);
        }
        return fields;
    }

    private static List<String> requirePolicyFields(Map<String, String> policy, String type,
                                                    boolean required) {
        String value = policy.get(type);
        if (value == null) {
            if (required) {
                throw invalid(POLICY_SECTION + " must define " + type);
            }
            return null;
        }
        List<String> fields = splitFields(POLICY_SECTION + " " + type, value);
        boolean supported = fields.equals(List.of("sub", "obj", "act"))
                || fields.equals(POLICY_FIELDS);
        if (!supported) {
            throw invalid(POLICY_SECTION + " " + type + " must be sub, obj, act or"
                    + " sub, obj, act, eft: " + value);
        }
        return fields;
    }

    private static List<String> splitFields(String section, String value) {
        List<String> fields = new ArrayList<>();
        for (String token : value.split(",", -1)) {
            String field = token.trim();
            if (field.isEmpty()) {
                throw invalid(section + " contains an empty field: " + value);
            }
            fields.add(field);
        }
        return fields;
    }

    private static boolean requireRoleDefinition(Map<String, String> section) {
        if (section == null) {
            return false;
        }
        requireOnlyKeys(section, Set.of("g"), ROLE_SECTION);
        String value = section.get("g");
        if (value == null || !"_,_".equals(normalizeWhitespace(value))) {
            throw invalid(ROLE_SECTION + " must define g = _, _: " + value);
        }
        return true;
    }

    private static String normalizeWhitespace(String value) {
        return value.replaceAll("\\s+", "");
    }

    private static ValidationException invalid(String message) {
        return new ValidationException(CODE, message);
    }

    private record Ref(String holder, String field) {

        @Override
        public String toString() {
            return holder + "." + field;
        }
    }

    private static final class MatcherParser {

        private final String expression;

        private final Map<String, List<String>> declaredPolicies;

        private final boolean grouping;

        private int position;

        private MatcherParser(String expression, Map<String, List<String>> declaredPolicies,
                              boolean grouping) {
            this.expression = expression;
            this.declaredPolicies = declaredPolicies;
            this.grouping = grouping;
        }

        PolicyModelDefinition.Matcher parse() {
            PolicyModelDefinition.Matcher matcher = parseOr();
            skipWhitespace();
            if (position < expression.length()) {
                throw unexpected("a supported operator");
            }
            return matcher;
        }

        private PolicyModelDefinition.Matcher parseOr() {
            PolicyModelDefinition.Matcher left = parseAnd();
            while (consume("||")) {
                left = new PolicyModelDefinition.Or(left, parseAnd());
            }
            return left;
        }

        private PolicyModelDefinition.Matcher parseAnd() {
            PolicyModelDefinition.Matcher left = parseFactor();
            while (consume("&&")) {
                left = new PolicyModelDefinition.And(left, parseFactor());
            }
            return left;
        }

        private PolicyModelDefinition.Matcher parseFactor() {
            skipWhitespace();
            if (consume("(")) {
                PolicyModelDefinition.Matcher nested = parseOr();
                if (!consume(")")) {
                    throw unexpected("a closing parenthesis");
                }
                return nested;
            }
            if ("g".equals(peekIdentifier())) {
                return parseGrouping();
            }
            return parseComparison();
        }

        private PolicyModelDefinition.Matcher parseGrouping() {
            readIdentifier();
            if (!grouping) {
                throw invalid("Matcher uses g but [role_definition] does not declare g");
            }
            if (!consume("(")) {
                throw unexpected("an opening parenthesis after g");
            }
            Ref child = readReference();
            if (!consume(",")) {
                throw unexpected("a comma between g arguments");
            }
            Ref parent = readReference();
            if (!consume(")")) {
                throw unexpected("a closing parenthesis");
            }
            if (!"r".equals(child.holder()) || !"sub".equals(child.field())) {
                throw invalid("g() must link r.sub to a policy subject: " + child);
            }
            if ("r".equals(parent.holder()) || !"sub".equals(parent.field())) {
                throw invalid("g() must link r.sub to a policy subject: " + parent);
            }
            return new PolicyModelDefinition.Grouping(parent.holder());
        }

        private PolicyModelDefinition.Matcher parseComparison() {
            Ref left = readReference();
            if (!consume("==")) {
                throw unexpected("a == comparison after " + left);
            }
            Ref right = readReference();
            if ("r".equals(left.holder()) && !"r".equals(right.holder())) {
                return new PolicyModelDefinition.Comparison(left.field(), right.holder(),
                        right.field());
            }
            if (!"r".equals(left.holder()) && "r".equals(right.holder())) {
                return new PolicyModelDefinition.Comparison(right.field(), left.holder(),
                        left.field());
            }
            throw invalid("Comparisons must pair an r field with a p field: "
                    + left + " and " + right);
        }

        private Ref readReference() {
            String holder = readIdentifier();
            if (!"r".equals(holder) && !declaredPolicies.containsKey(holder)) {
                throw invalid("Unsupported policy model reference " + holder
                        + "; declare it in [policy_definition]");
            }
            if (!consume(".")) {
                throw unexpected("a field selector after " + holder);
            }
            String field = readIdentifier();
            if ("r".equals(holder)) {
                if (!REQUEST_FIELDS.contains(field)) {
                    throw invalid("Unsupported request field r." + field
                            + "; supported fields are sub, obj, act");
                }
                return new Ref(holder, field);
            }
            if (!declaredPolicies.get(holder).contains(field)
                    || !MATCHABLE_FIELDS.contains(field)) {
                throw invalid("Unsupported policy field " + holder + "." + field
                        + "; matcher fields are limited to sub, obj, act");
            }
            return new Ref(holder, field);
        }

        private String readIdentifier() {
            skipWhitespace();
            int start = position;
            while (position < expression.length()
                    && isIdentifierChar(expression.charAt(position))) {
                position++;
            }
            if (start == position) {
                throw unexpected("an identifier");
            }
            return expression.substring(start, position);
        }

        private String peekIdentifier() {
            skipWhitespace();
            int end = position;
            while (end < expression.length() && isIdentifierChar(expression.charAt(end))) {
                end++;
            }
            return expression.substring(position, end);
        }

        private boolean consume(String token) {
            skipWhitespace();
            if (expression.startsWith(token, position)) {
                position += token.length();
                return true;
            }
            return false;
        }

        private void skipWhitespace() {
            while (position < expression.length()
                    && Character.isWhitespace(expression.charAt(position))) {
                position++;
            }
        }

        private static boolean isIdentifierChar(char character) {
            return Character.isLetterOrDigit(character) || character == '_';
        }

        private ValidationException unexpected(String expectation) {
            String remaining = position < expression.length()
                    ? expression.substring(position) : "<end>";
            return invalid("Unsupported policy model matcher syntax; expected " + expectation
                    + " at: " + remaining);
        }
    }
}
package cn.tolim.brainid.communal.data.authorization;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.BiPredicate;

public record PolicyModelDefinition(
        List<String> policyTypes,
        boolean grouping,
        Matcher matcher) {

    public sealed interface Matcher permits Comparison, Grouping, And, Or {

        boolean matches(Evaluation evaluation);
    }

    public record Comparison(String requestField, String policyType, String policyField)
            implements Matcher {

        @Override
        public boolean matches(Evaluation evaluation) {
            Map<String, String> policy = evaluation.policies().get(policyType);
            String policyValue = policy == null ? null : policy.get(policyField);
            // A declared policy type without stored rules binds no field, so it never matches.
            return policyValue != null
                    && Objects.equals(evaluation.request().get(requestField), policyValue);
        }
    }

    public record Grouping(String policyType) implements Matcher {

        @Override
        public boolean matches(Evaluation evaluation) {
            Map<String, String> policy = evaluation.policies().get(policyType);
            String parent = policy == null ? null : policy.get("sub");
            return parent != null
                    && evaluation.grouping().test(evaluation.request().get("sub"), parent);
        }
    }

    public record And(Matcher left, Matcher right) implements Matcher {

        @Override
        public boolean matches(Evaluation evaluation) {
            return left.matches(evaluation) && right.matches(evaluation);
        }
    }

    public record Or(Matcher left, Matcher right) implements Matcher {

        @Override
        public boolean matches(Evaluation evaluation) {
            return left.matches(evaluation) || right.matches(evaluation);
        }
    }

    public record Evaluation(
            Map<String, String> request,
            Map<String, Map<String, String>> policies,
            BiPredicate<String, String> grouping) {
    }
}
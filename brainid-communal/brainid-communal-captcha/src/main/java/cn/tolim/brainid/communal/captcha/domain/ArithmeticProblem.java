package cn.tolim.brainid.communal.captcha.domain;

import java.util.Objects;

public record ArithmeticProblem(int left, ArithmeticOperator operator, int right) {

    public static final int MIN_OPERAND = 1;
    public static final int MAX_OPERAND = 9;

    public ArithmeticProblem {
        Objects.requireNonNull(operator, "operator must not be null");
        requireOperand("left", left);
        requireOperand("right", right);
        if (operator == ArithmeticOperator.MINUS && left < right) {
            throw new IllegalArgumentException(
                    "left must be at least right for subtraction: " + left + " < " + right);
        }
    }

    public String question() {
        return left + " " + operator.symbol() + " " + right + " = ?";
    }

    public String answer() {
        int result = operator == ArithmeticOperator.PLUS ? left + right : left - right;
        return Integer.toString(result);
    }

    private static void requireOperand(String name, int value) {
        if (value < MIN_OPERAND || value > MAX_OPERAND) {
            throw new IllegalArgumentException(
                    name + " must be between " + MIN_OPERAND + " and " + MAX_OPERAND + " but was " + value);
        }
    }
}
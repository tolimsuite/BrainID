package cn.tolim.brainid.communal.captcha.domain;

public enum ArithmeticOperator {
    PLUS("+"),
    MINUS("-");

    private final String symbol;

    ArithmeticOperator(String symbol) {
        this.symbol = symbol;
    }

    public String symbol() {
        return symbol;
    }
}
package cn.tolim.brainid.communal.protocol.cas.ticket.generator;

public interface NumericGenerator {

    String getNextNumberAsString();

    int maxLength();

    int minLength();
}

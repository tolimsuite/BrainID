package cn.tolim.brainid.communal.protocol.cas.ticket.generator;

public interface TicketRandomStringGenerator {

    int getMinLength();

    int getMaxLength();

    String getNewString();

    byte[] getNewStringAsBytes();
}

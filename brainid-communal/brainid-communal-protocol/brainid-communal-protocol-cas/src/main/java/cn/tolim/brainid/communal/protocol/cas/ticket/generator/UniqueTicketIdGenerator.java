package cn.tolim.brainid.communal.protocol.cas.ticket.generator;

public interface UniqueTicketIdGenerator {

    String getNewTicketId(String prefix);
}

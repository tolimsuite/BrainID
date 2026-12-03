package cn.tolim.brainid.communal.protocol.cas.ticket.generator;

public class DefaultUniqueTicketIdGeneratorTest {

    public static void main(String[] args) {
        DefaultUniqueTicketIdGenerator t = new DefaultUniqueTicketIdGenerator();
        System.out.println(t.getNewTicketId("ST"));
    }

}

package cn.tolim.brainid.communal.protocol.cas.ticket;

public interface Service {
    String getId();

    boolean matches(Service service);
}

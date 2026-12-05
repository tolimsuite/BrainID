package cn.tolim.brainid.communal.data.eventsourcing;

public record Actor(String id, String name) {

    public static final Actor SYSTEM = new Actor("system", "system");
}
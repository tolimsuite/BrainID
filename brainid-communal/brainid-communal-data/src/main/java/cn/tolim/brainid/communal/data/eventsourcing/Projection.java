package cn.tolim.brainid.communal.data.eventsourcing;

public interface Projection {

    String name();

    // A projection must upsert by event id so applying the same event twice is harmless.
    void apply(DomainEvent event);

    default boolean supports(String aggregateType) {
        return true;
    }
}
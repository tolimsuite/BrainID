package cn.tolim.brainid.communal.data.eventsourcing;

public interface ProjectionFailureRepository {

    void record(String projector, String eventId, String error);
}
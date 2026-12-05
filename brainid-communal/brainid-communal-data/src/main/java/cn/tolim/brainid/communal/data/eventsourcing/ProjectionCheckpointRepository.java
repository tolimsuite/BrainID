package cn.tolim.brainid.communal.data.eventsourcing;

public interface ProjectionCheckpointRepository {

    long position(String projector, String instId);

    void save(String projector, String instId, long position);
}
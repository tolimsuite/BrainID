package cn.tolim.brainid.communal.data.eventsourcing;

import java.util.ArrayList;
import java.util.List;

final class FakeProjectionFailureRepository implements ProjectionFailureRepository {

    record Failure(String projector, String eventId, String error) {
    }

    private final List<Failure> recorded = new ArrayList<>();

    @Override
    public void record(String projector, String eventId, String error) {
        recorded.add(new Failure(projector, eventId, error));
    }

    List<Failure> recorded() {
        return List.copyOf(recorded);
    }
}
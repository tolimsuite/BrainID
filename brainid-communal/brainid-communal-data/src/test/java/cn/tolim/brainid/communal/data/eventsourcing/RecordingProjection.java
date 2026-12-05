package cn.tolim.brainid.communal.data.eventsourcing;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

final class RecordingProjection implements Projection {

    private final String name;
    private final Set<String> supportedTypes;
    private final List<Long> appliedSeqs = new ArrayList<>();
    private long failureSeq = -1L;

    RecordingProjection(String name) {
        this(name, Set.of());
    }

    RecordingProjection(String name, Set<String> supportedTypes) {
        this.name = name;
        this.supportedTypes = supportedTypes;
    }

    void failAtSeq(long seq) {
        this.failureSeq = seq;
    }

    List<Long> appliedSeqs() {
        return List.copyOf(appliedSeqs);
    }

    @Override
    public String name() {
        return name;
    }

    @Override
    public void apply(DomainEvent event) {
        if (event.seq() == failureSeq) {
            throw new IllegalStateException("Projection " + name + " failed at sequence "
                    + event.seq());
        }
        appliedSeqs.add(event.seq());
    }

    @Override
    public boolean supports(String aggregateType) {
        return supportedTypes.isEmpty() || supportedTypes.contains(aggregateType);
    }
}
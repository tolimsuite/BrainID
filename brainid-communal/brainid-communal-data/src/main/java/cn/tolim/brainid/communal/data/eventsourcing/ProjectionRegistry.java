package cn.tolim.brainid.communal.data.eventsourcing;

import cn.tolim.brainid.communal.core.error.NotFoundException;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
public class ProjectionRegistry {

    private final Map<String, Projection> projections;

    public ProjectionRegistry(List<Projection> projections) {
        Map<String, Projection> byName = new LinkedHashMap<>();
        for (Projection projection : projections) {
            Projection existing = byName.putIfAbsent(projection.name(), projection);
            if (existing != null) {
                throw new IllegalStateException("Duplicate projection name " + projection.name()
                        + " declared by " + existing.getClass().getName() + " and "
                        + projection.getClass().getName());
            }
        }
        this.projections = Collections.unmodifiableMap(byName);
    }

    public List<Projection> all() {
        return List.copyOf(projections.values());
    }

    public Projection require(String name) {
        Projection projection = projections.get(name);
        if (projection == null) {
            throw new NotFoundException("PROJECTION_NOT_FOUND",
                    "Projection was not found: " + name);
        }
        return projection;
    }
}
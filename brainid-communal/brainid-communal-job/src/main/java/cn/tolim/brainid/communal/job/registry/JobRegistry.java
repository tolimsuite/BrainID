package cn.tolim.brainid.communal.job.registry;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.job.domain.ScheduledJob;
import cn.tolim.brainid.communal.job.error.JobErrorCodes;

public final class JobRegistry {

    private final Map<String, ScheduledJob> jobs = new ConcurrentHashMap<>();

    public void register(ScheduledJob job) {
        if (job == null) {
            throw new IllegalArgumentException("job must not be null");
        }
        String name = job.name();
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("job name must not be blank");
        }
        if (jobs.putIfAbsent(name, job) != null) {
            throw new IllegalArgumentException("duplicate job name: " + name);
        }
    }

    public List<ScheduledJob> jobs() {
        return jobs.values().stream().sorted(Comparator.comparing(ScheduledJob::name)).toList();
    }

    public ScheduledJob require(String name) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("job name must not be blank");
        }
        ScheduledJob job = jobs.get(name);
        if (job == null) {
            throw new NotFoundException(JobErrorCodes.JOB_NOT_FOUND, "scheduled job not found: " + name);
        }
        return job;
    }
}
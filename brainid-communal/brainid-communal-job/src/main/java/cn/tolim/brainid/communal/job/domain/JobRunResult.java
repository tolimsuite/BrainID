package cn.tolim.brainid.communal.job.domain;

import java.time.Instant;

public record JobRunResult(
        String jobName, JobRunStatus status, Instant startedAt, Instant finishedAt, String error) {

    public JobRunResult {
        if (jobName == null || jobName.isBlank()) {
            throw new IllegalArgumentException("jobName must not be blank");
        }
        if (status == null) {
            throw new IllegalArgumentException("status must not be null");
        }
        if (startedAt == null) {
            throw new IllegalArgumentException("startedAt must not be null");
        }
        if (finishedAt == null) {
            throw new IllegalArgumentException("finishedAt must not be null");
        }
        if (finishedAt.isBefore(startedAt)) {
            throw new IllegalArgumentException("finishedAt must not be before startedAt");
        }
        if (status == JobRunStatus.SUCCESS && error != null) {
            throw new IllegalArgumentException("error must be absent for a SUCCESS result");
        }
        if (status == JobRunStatus.FAILED && (error == null || error.isBlank())) {
            throw new IllegalArgumentException("error must be present for a FAILED result");
        }
    }
}
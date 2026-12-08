package cn.tolim.brainid.communal.job.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.time.Instant;

import org.junit.jupiter.api.Test;

class JobRunResultTest {

    private static final Instant STARTED_AT = Instant.parse("2026-05-01T10:00:00Z");
    private static final Instant FINISHED_AT = STARTED_AT.plusSeconds(3);

    @Test
    void carriesTheOutcomeOfOneRun() {
        JobRunResult result = new JobRunResult("outbox", JobRunStatus.SUCCESS, STARTED_AT, FINISHED_AT, null);

        assertThat(result.jobName()).isEqualTo("outbox");
        assertThat(result.status()).isEqualTo(JobRunStatus.SUCCESS);
        assertThat(result.startedAt()).isEqualTo(STARTED_AT);
        assertThat(result.finishedAt()).isEqualTo(FINISHED_AT);
        assertThat(result.error()).isNull();
    }

    @Test
    void rejectsBlankJobName() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new JobRunResult(" ", JobRunStatus.SUCCESS, STARTED_AT, FINISHED_AT, null))
                .withMessage("jobName must not be blank");
    }

    @Test
    void rejectsMissingStatus() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new JobRunResult("outbox", null, STARTED_AT, FINISHED_AT, null))
                .withMessage("status must not be null");
    }

    @Test
    void rejectsMissingTimestamps() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new JobRunResult("outbox", JobRunStatus.SUCCESS, null, FINISHED_AT, null))
                .withMessage("startedAt must not be null");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new JobRunResult("outbox", JobRunStatus.SUCCESS, STARTED_AT, null, null))
                .withMessage("finishedAt must not be null");
    }

    @Test
    void rejectsFinishBeforeStart() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new JobRunResult("outbox", JobRunStatus.SUCCESS, FINISHED_AT, STARTED_AT, null))
                .withMessage("finishedAt must not be before startedAt");
    }

    @Test
    void rejectsErrorOnSuccess() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new JobRunResult(
                        "outbox", JobRunStatus.SUCCESS, STARTED_AT, FINISHED_AT, "failed"))
                .withMessage("error must be absent for a SUCCESS result");
    }

    @Test
    void rejectsFailureWithoutError() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new JobRunResult("outbox", JobRunStatus.FAILED, STARTED_AT, FINISHED_AT, null))
                .withMessage("error must be present for a FAILED result");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new JobRunResult("outbox", JobRunStatus.FAILED, STARTED_AT, FINISHED_AT, " "))
                .withMessage("error must be present for a FAILED result");
    }
}
package cn.tolim.brainid.communal.job.registry;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.job.domain.ScheduledJob;
import cn.tolim.brainid.communal.job.error.JobErrorCodes;
import org.junit.jupiter.api.Test;

class JobRegistryTest {

    private final JobRegistry registry = new JobRegistry();

    @Test
    void listsRegisteredJobsByName() {
        ScheduledJob outbox = new NoopJob("outbox");
        ScheduledJob cleanup = new NoopJob("cleanup");

        registry.register(outbox);
        registry.register(cleanup);

        assertThat(registry.jobs()).extracting(ScheduledJob::name).containsExactly("cleanup", "outbox");
        assertThat(registry.require("outbox")).isSameAs(outbox);
    }

    @Test
    void rejectsDuplicateJobName() {
        registry.register(new NoopJob("cleanup"));

        assertThatIllegalArgumentException()
                .isThrownBy(() -> registry.register(new NoopJob("cleanup")))
                .withMessage("duplicate job name: cleanup");
    }

    @Test
    void rejectsMissingJob() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> registry.register(null))
                .withMessage("job must not be null");
    }

    @Test
    void rejectsBlankJobName() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> registry.register(new NoopJob(" ")))
                .withMessage("job name must not be blank");
    }

    @Test
    void failsRequireWithNotFoundForUnknownName() {
        assertThatExceptionOfType(NotFoundException.class)
                .isThrownBy(() -> registry.require("missing"))
                .withMessage("scheduled job not found: missing")
                .satisfies(exception -> assertThat(exception.getCode()).isEqualTo(JobErrorCodes.JOB_NOT_FOUND));
    }

    @Test
    void rejectsBlankNameOnRequire() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> registry.require(" "))
                .withMessage("job name must not be blank");
    }

    private record NoopJob(String name) implements ScheduledJob {

        @Override
        public void run() {
        }
    }
}
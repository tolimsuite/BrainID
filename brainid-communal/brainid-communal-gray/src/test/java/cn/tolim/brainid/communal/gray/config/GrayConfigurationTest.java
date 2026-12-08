package cn.tolim.brainid.communal.gray.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import cn.tolim.brainid.communal.gray.domain.GrayMode;
import cn.tolim.brainid.communal.gray.policy.GrayPolicy;

class GrayConfigurationTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(GrayConfiguration.class);

    @Test
    void registersGrayPolicyFromDefaults() {
        runner.run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context).hasSingleBean(GrayPolicy.class);
            GrayPolicy policy = context.getBean(GrayPolicy.class);

            assertThat(policy.mode()).isEqualTo(GrayMode.OFF);
            assertThat(policy.isGray("tenant-a")).isFalse();
        });
    }

    @Test
    void buildsPolicyFromConfiguredProperties() {
        runner.withPropertyValues(
                        "brainid.gray.mode=ALLOWLIST",
                        "brainid.gray.allow-list[0]=tenant-a")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    GrayPolicy policy = context.getBean(GrayPolicy.class);

                    assertThat(policy.mode()).isEqualTo(GrayMode.ALLOWLIST);
                    assertThat(policy.isGray("tenant-a")).isTrue();
                    assertThat(policy.isGray("tenant-b")).isFalse();
                });
    }

    @Test
    void failsStartupWhenPercentageOutOfRange() {
        runner.withPropertyValues("brainid.gray.percentage=101")
                .run(context -> {
                    assertThat(context).hasFailed();
                    assertThat(context.getStartupFailure())
                            .hasStackTraceContaining("brainid.gray.percentage must be between 0 and 100: 101");
                });
    }

    @Test
    void failsStartupWhenAllowListEntryIsBlank() {
        runner.withPropertyValues(
                        "brainid.gray.mode=ALLOWLIST",
                        "brainid.gray.allow-list[0]=")
                .run(context -> {
                    assertThat(context).hasFailed();
                    assertThat(context.getStartupFailure())
                            .hasStackTraceContaining("brainid.gray.allowList must not contain blank entries");
                });
    }

    @Test
    void failsStartupWhenModeIsUnknown() {
        runner.withPropertyValues("brainid.gray.mode=PARTIAL")
                .run(context -> {
                    assertThat(context).hasFailed();
                    assertThat(context.getStartupFailure())
                            .hasStackTraceContaining("PARTIAL");
                });
    }
}
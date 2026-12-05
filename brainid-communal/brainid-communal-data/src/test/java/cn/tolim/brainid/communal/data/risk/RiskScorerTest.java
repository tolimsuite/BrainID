package cn.tolim.brainid.communal.data.risk;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class RiskScorerTest {

    private final RiskScorer scorer = new RiskScorer();

    @Test
    void scoresLowForMfaDisabledOnly() {
        RiskScorer.RiskAssessment assessment =
                scorer.assess(new RiskFactors(0, false, false, false, true));

        assertThat(assessment.score()).isEqualTo(10);
        assertThat(assessment.level()).isEqualTo(RiskLevel.LOW);
        assertThat(assessment.factors()).containsExactly(RiskScorer.FACTOR_MFA_DISABLED);
    }

    @Test
    void scoresMediumWhenNewIpNewAgentAndMfaDisabled() {
        RiskScorer.RiskAssessment assessment =
                scorer.assess(new RiskFactors(0, true, true, false, true));

        assertThat(assessment.score()).isEqualTo(40);
        assertThat(assessment.level()).isEqualTo(RiskLevel.MEDIUM);
        assertThat(assessment.factors()).containsExactly(
                RiskScorer.FACTOR_NEW_IP,
                RiskScorer.FACTOR_NEW_USER_AGENT,
                RiskScorer.FACTOR_MFA_DISABLED);
    }

    @Test
    void scoresHighWhenFailuresCombineWithNewIpRegionChangeAndMfaDisabled() {
        RiskScorer.RiskAssessment assessment =
                scorer.assess(new RiskFactors(2, true, false, true, true));

        assertThat(assessment.score()).isEqualTo(70);
        assertThat(assessment.level()).isEqualTo(RiskLevel.HIGH);
        assertThat(assessment.factors()).containsExactly(
                RiskScorer.FACTOR_FAILED_LOGINS,
                RiskScorer.FACTOR_NEW_IP,
                RiskScorer.FACTOR_REGION_CHANGE,
                RiskScorer.FACTOR_MFA_DISABLED);
    }

    @Test
    void capsFailedLoginContribution() {
        RiskScorer.RiskAssessment assessment =
                scorer.assess(new RiskFactors(9, false, false, false, false));

        assertThat(assessment.score()).isEqualTo(40);
        assertThat(assessment.level()).isEqualTo(RiskLevel.MEDIUM);
    }

    @Test
    void reportsNoFactorsForASixthCleanLogin() {
        RiskScorer.RiskAssessment assessment =
                scorer.assess(new RiskFactors(0, false, false, false, false));

        assertThat(assessment.score()).isZero();
        assertThat(assessment.level()).isEqualTo(RiskLevel.LOW);
        assertThat(assessment.factors()).isEmpty();
    }

    @Test
    void appliesInclusiveLevelThresholds() {
        assertThat(scorer.level(39)).isEqualTo(RiskLevel.LOW);
        assertThat(scorer.level(40)).isEqualTo(RiskLevel.MEDIUM);
        assertThat(scorer.level(69)).isEqualTo(RiskLevel.MEDIUM);
        assertThat(scorer.level(70)).isEqualTo(RiskLevel.HIGH);
    }
}
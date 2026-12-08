package cn.tolim.brainid.communal.captcha.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.jupiter.api.Test;

class ArithmeticProblemTest {

    @Test
    void formatsAdditionQuestionAndAnswer() {
        ArithmeticProblem problem = new ArithmeticProblem(3, ArithmeticOperator.PLUS, 5);

        assertThat(problem.question()).isEqualTo("3 + 5 = ?");
        assertThat(problem.answer()).isEqualTo("8");
    }

    @Test
    void formatsSubtractionQuestionAndAnswer() {
        ArithmeticProblem problem = new ArithmeticProblem(9, ArithmeticOperator.MINUS, 4);

        assertThat(problem.question()).isEqualTo("9 - 4 = ?");
        assertThat(problem.answer()).isEqualTo("5");
    }

    @Test
    void supportsZeroDifference() {
        ArithmeticProblem problem = new ArithmeticProblem(7, ArithmeticOperator.MINUS, 7);

        assertThat(problem.question()).isEqualTo("7 - 7 = ?");
        assertThat(problem.answer()).isEqualTo("0");
    }

    @Test
    void rejectsOperandsOutsideRange() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new ArithmeticProblem(0, ArithmeticOperator.PLUS, 5))
                .withMessage("left must be between 1 and 9 but was 0");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new ArithmeticProblem(3, ArithmeticOperator.PLUS, 10))
                .withMessage("right must be between 1 and 9 but was 10");
    }

    @Test
    void rejectsSubtractionWithNegativeResult() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new ArithmeticProblem(3, ArithmeticOperator.MINUS, 5))
                .withMessage("left must be at least right for subtraction: 3 < 5");
    }
}
package cn.tolim.brainid.communal.core.page;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.jupiter.api.Test;

class PageQueryTest {

    @Test
    void appliesDefaultsWhenParametersAreMissing() {
        PageQuery query = PageQuery.of(null, null);

        assertThat(query.page()).isEqualTo(PageQuery.DEFAULT_PAGE);
        assertThat(query.size()).isEqualTo(PageQuery.DEFAULT_SIZE);
    }

    @Test
    void keepsExplicitParameters() {
        PageQuery query = PageQuery.of(3, 50);

        assertThat(query.page()).isEqualTo(3);
        assertThat(query.size()).isEqualTo(50);
    }

    @Test
    void capsSizeAtMaximum() {
        PageQuery query = PageQuery.of(1, PageQuery.MAX_SIZE + 100);

        assertThat(query.size()).isEqualTo(PageQuery.MAX_SIZE);
    }

    @Test
    void computesOffset() {
        assertThat(new PageQuery(3, 10).offset()).isEqualTo(20L);
    }

    @Test
    void rejectsInvalidPage() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new PageQuery(0, 10))
                .withMessage("page must be at least 1");
    }

    @Test
    void rejectsInvalidSize() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new PageQuery(1, 0))
                .withMessage("size must be at least 1");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new PageQuery(1, PageQuery.MAX_SIZE + 1))
                .withMessage("size must not exceed " + PageQuery.MAX_SIZE);
    }

    @Test
    void computesOffsetForLargestPageWithoutOverflow() {
        assertThat(new PageQuery(Integer.MAX_VALUE, PageQuery.MAX_SIZE).offset())
                .isEqualTo(2_147_483_646L * PageQuery.MAX_SIZE);
    }

    @Test
    void appliesPageDefaultIndependentlyOfSize() {
        PageQuery query = PageQuery.of(null, 25);

        assertThat(query.page()).isEqualTo(PageQuery.DEFAULT_PAGE);
        assertThat(query.size()).isEqualTo(25);
    }

    @Test
    void rejectsOutOfRangeValuesFromFactory() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> PageQuery.of(0, 10))
                .withMessage("page must be at least 1");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> PageQuery.of(1, 0))
                .withMessage("size must be at least 1");
    }
}
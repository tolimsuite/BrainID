package cn.tolim.brainid.openapi.identity;

import cn.tolim.brainid.communal.core.error.ValidationException;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OpenApiPageTest {

    @Test
    void normalizesNonPositivePagesToTheFirstPage() {
        assertThat(OpenApiPage.pageNumber(0)).isEqualTo(1);
        assertThat(OpenApiPage.pageNumber(-7)).isEqualTo(1);
    }

    @Test
    void rejectsPagesAboveTheSupportedMaximum() {
        assertThatThrownBy(() -> OpenApiPage.pageNumber(OpenApiPage.MAX_PAGE + 1))
                .isInstanceOfSatisfying(ValidationException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("PAGE_OUT_OF_RANGE"));
    }

    @Test
    void computesOffsetsAsLongsSoTheyNeverWrapNegative() {
        assertThat(OpenApiPage.offset(OpenApiPage.MAX_PAGE, OpenApiPage.MAX_SIZE))
                .isEqualTo(99_999_900L);
        assertThat(OpenApiPage.offset(2, 20)).isEqualTo(20L);
    }

    @Test
    void capsPageSizesAtTheMaximum() {
        assertThat(OpenApiPage.pageSize(0)).isEqualTo(OpenApiPage.DEFAULT_SIZE);
        assertThat(OpenApiPage.pageSize(5_000)).isEqualTo(OpenApiPage.MAX_SIZE);
    }

    @Test
    void capsTotalPagesInsteadOfOverflowing() {
        assertThat(OpenApiPage.totalPages(0, 20)).isZero();
        assertThat(OpenApiPage.totalPages(41, 20)).isEqualTo(3);
        assertThat(OpenApiPage.totalPages(Long.MAX_VALUE, 20)).isEqualTo(Integer.MAX_VALUE);
    }

    @Test
    void reportsPageMetadataForTheRequestedWindow() {
        OpenApiPage<String> page = OpenApiPage.of(List.of("row"), 2, 20, 21);

        assertThat(page.page()).isEqualTo(2);
        assertThat(page.size()).isEqualTo(20);
        assertThat(page.totalPages()).isEqualTo(2);
        assertThat(page.totalElements()).isEqualTo(21);
        assertThat(page.items()).containsExactly("row");
    }
}
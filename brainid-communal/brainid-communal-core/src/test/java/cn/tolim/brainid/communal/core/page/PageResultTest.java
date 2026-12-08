package cn.tolim.brainid.communal.core.page;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

class PageResultTest {

    @Test
    void keepsPageMetadata() {
        PageResult<String> page = new PageResult<>(List.of("a", "b"), 2, 2, 5);

        assertThat(page.items()).containsExactly("a", "b");
        assertThat(page.page()).isEqualTo(2);
        assertThat(page.size()).isEqualTo(2);
        assertThat(page.total()).isEqualTo(5);
    }

    @Test
    void copiesItems() {
        List<String> source = new ArrayList<>(List.of("a"));
        PageResult<String> page = new PageResult<>(source, 1, 10, 1);

        source.add("b");

        assertThat(page.items()).containsExactly("a");
    }

    @Test
    void rejectsMissingItems() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new PageResult<String>(null, 1, 10, 0))
                .withMessage("items must not be null");
    }

    @Test
    void rejectsInvalidPage() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new PageResult<>(List.of(), 0, 10, 0))
                .withMessage("page must be at least 1");
    }

    @Test
    void rejectsInvalidSize() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new PageResult<>(List.of(), 1, 0, 0))
                .withMessage("size must be at least 1");
    }

    @Test
    void rejectsNegativeTotal() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new PageResult<>(List.of(), 1, 10, -1))
                .withMessage("total must not be negative");
    }

    @Test
    void buildsFromQuery() {
        PageResult<String> page = PageResult.of(List.of("a"), new PageQuery(2, 5), 6);

        assertThat(page.items()).containsExactly("a");
        assertThat(page.page()).isEqualTo(2);
        assertThat(page.size()).isEqualTo(5);
        assertThat(page.total()).isEqualTo(6);
    }

    @Test
    void mapsItemsAndKeepsMetadata() {
        PageResult<String> page = new PageResult<>(List.of("a", "bb"), 2, 5, 10);

        PageResult<Integer> mapped = page.map(String::length);

        assertThat(mapped.items()).containsExactly(1, 2);
        assertThat(mapped.page()).isEqualTo(2);
        assertThat(mapped.size()).isEqualTo(5);
        assertThat(mapped.total()).isEqualTo(10);
    }

    @Test
    void mapsEmptyPageKeepingMetadata() {
        PageResult<String> page = new PageResult<>(List.of(), 2, 5, 11);

        PageResult<Integer> mapped = page.map(String::length);

        assertThat(mapped.items()).isEmpty();
        assertThat(mapped.page()).isEqualTo(2);
        assertThat(mapped.size()).isEqualTo(5);
        assertThat(mapped.total()).isEqualTo(11);
    }

    @Test
    void chainsMapsKeepingMetadata() {
        PageResult<String> page = PageResult.of(List.of("ab", "cde"), new PageQuery(2, 10), 12);

        PageResult<Integer> mapped = page.map(String::length).map(length -> length * 10);

        assertThat(mapped.items()).containsExactly(20, 30);
        assertThat(mapped.page()).isEqualTo(2);
        assertThat(mapped.size()).isEqualTo(10);
        assertThat(mapped.total()).isEqualTo(12);
    }

    @Test
    void createsEmptyPageFromQuery() {
        PageResult<String> page = PageResult.of(List.of(), new PageQuery(1, 10), 0);

        assertThat(page.items()).isEmpty();
        assertThat(page.page()).isEqualTo(1);
        assertThat(page.size()).isEqualTo(10);
        assertThat(page.total()).isZero();
    }

    @Test
    void reportsWhetherAnotherPageExists() {
        assertThat(new PageResult<>(List.of(), 1, 10, 25).hasNext()).isTrue();
        assertThat(new PageResult<>(List.of(), 3, 10, 25).hasNext()).isFalse();
        assertThat(new PageResult<>(List.of(), 1, 10, 10).hasNext()).isFalse();
        assertThat(new PageResult<>(List.of(), 1, 10, 0).hasNext()).isFalse();
    }

    @Test
    void hasNextDoesNotOverflowOnLargePages() {
        assertThat(new PageResult<>(List.of(), Integer.MAX_VALUE, 200, 10L).hasNext()).isFalse();
    }
}
package cn.tolim.brainid.communal.data.pagination;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import cn.tolim.brainid.communal.core.page.PageQuery;
import cn.tolim.brainid.communal.core.page.PageResult;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.junit.jupiter.api.Test;

class PaginationTest {

    @Test
    void mapsQueryToPage() {
        Page<String> page = Pagination.toPage(new PageQuery(3, 25));

        assertThat(page.getCurrent()).isEqualTo(3);
        assertThat(page.getSize()).isEqualTo(25);
        assertThat(page.searchCount()).isTrue();
    }

    @Test
    void mapsPageToResult() {
        Page<String> page = new Page<>(2, 2, 5);
        page.setRecords(List.of("third", "fourth"));

        PageResult<String> result = Pagination.toResult(page);

        assertThat(result.items()).containsExactly("third", "fourth");
        assertThat(result.page()).isEqualTo(2);
        assertThat(result.size()).isEqualTo(2);
        assertThat(result.total()).isEqualTo(5);
        assertThat(result.hasNext()).isTrue();
    }

    @Test
    void mapsEmptyPageToResult() {
        Page<String> page = new Page<>(1, 20, 0);
        page.setRecords(List.of());

        PageResult<String> result = Pagination.toResult(page);

        assertThat(result.items()).isEmpty();
        assertThat(result.page()).isEqualTo(1);
        assertThat(result.size()).isEqualTo(20);
        assertThat(result.total()).isZero();
        assertThat(result.hasNext()).isFalse();
    }
}
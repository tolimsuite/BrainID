package cn.tolim.brainid.communal.data.pagination;

import cn.tolim.brainid.communal.core.page.PageQuery;
import cn.tolim.brainid.communal.core.page.PageResult;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

public final class Pagination {

    private Pagination() {
    }

    public static <T> Page<T> toPage(PageQuery query) {
        return new Page<>(query.page(), query.size());
    }

    public static <T> PageResult<T> toResult(IPage<T> page) {
        return new PageResult<>(
                page.getRecords(),
                Math.toIntExact(page.getCurrent()),
                Math.toIntExact(page.getSize()),
                page.getTotal());
    }
}
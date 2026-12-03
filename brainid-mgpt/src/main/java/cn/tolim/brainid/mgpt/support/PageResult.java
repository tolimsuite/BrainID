package cn.tolim.brainid.mgpt.support;

import cn.tolim.brainid.communal.data.jpa.entity.JpaPageResults;

import java.util.List;
import java.util.function.Function;

public record PageResult<T>(
        int page,
        int total,
        int totalPage,
        long records,
        List<T> rows) {

    public static <S, T> PageResult<T> from(JpaPageResults<S> source,
                                            Function<S, T> mapper) {
        List<T> rows = source.getRows() == null
                ? List.of()
                : source.getRows().stream().map(mapper).toList();
        return new PageResult<>(
                source.getPage(),
                source.getTotal(),
                source.getTotalPage(),
                source.getRecords(),
                rows);
    }
}

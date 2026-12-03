package cn.tolim.brainid.communal.data.jpa;

import cn.tolim.brainid.communal.data.jpa.support.JpaMapperSqlProvider;
import org.apache.ibatis.annotations.InsertProvider;

import java.io.Serializable;
import java.util.List;

public interface IJpaMapper<T, ID extends Serializable> {

    @InsertProvider(type = JpaMapperSqlProvider.class, method = "insert")
    int insert(T entity);

    List<T> fetchPageResults(T entity);
}

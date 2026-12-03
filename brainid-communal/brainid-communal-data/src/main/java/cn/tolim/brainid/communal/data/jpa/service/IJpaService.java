package cn.tolim.brainid.communal.data.jpa.service;

import cn.tolim.brainid.communal.data.jpa.entity.JpaPageResults;
import cn.tolim.brainid.communal.data.jpa.query.LambdaQuery;
import cn.tolim.brainid.communal.data.jpa.query.Query;

import java.io.Serializable;
import java.util.List;

public interface IJpaService<T, ID extends Serializable> {

    @Deprecated
    T get(ID id);

    T get(ID id, ID partitionKey);

    T get(T entity);

    T get(Query query);

    T get(LambdaQuery<T> lambdaQuery);

    List<T> query(T entity);

    List<T> query(Query query);

    List<T> query(LambdaQuery<T> lambdaQuery);

    JpaPageResults<T> fetchPageResults(T entity);

    JpaPageResults<T> fetchPageResults(String mapperId, T entity);

    List<T> find(String filter, Object[] args, int[] argTypes);

    List<T> find(String filter);

    T findOne(String filter, Object[] args, int[] argTypes);

    T findOne(String filter);

    T findById(ID id);

    T findById(ID id, ID partitionKey);

    List<T> findByIds(List<ID> idList);

    List<T> findAll();

    boolean insert(T entity);

    boolean insertBatch(List<T> entities);

    @Deprecated
    boolean update(T entity);

    boolean update(T entity, ID partitionKey);

    @Deprecated
    boolean delete(ID id);

    boolean delete(ID id, ID partitionKey);

    boolean deleteById(ID id);

    boolean delete(T entity);

    @Deprecated
    boolean deleteBatch(List<ID> idList);

    boolean deleteBatch(List<ID> idList, ID partitionKey);

    boolean delete(Query query);

    boolean delete(LambdaQuery<T> lambdaQuery);

    long count(Query query);

    boolean existsById(ID id);
}

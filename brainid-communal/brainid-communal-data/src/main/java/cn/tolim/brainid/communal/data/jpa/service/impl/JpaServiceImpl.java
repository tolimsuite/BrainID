package cn.tolim.brainid.communal.data.jpa.service.impl;

import cn.tolim.brainid.communal.data.jpa.IJpaMapper;
import cn.tolim.brainid.communal.data.jpa.entity.JpaEntity;
import cn.tolim.brainid.communal.data.jpa.entity.JpaPage;
import cn.tolim.brainid.communal.data.jpa.entity.JpaPageResults;
import cn.tolim.brainid.communal.data.jpa.query.Condition;
import cn.tolim.brainid.communal.data.jpa.query.LambdaQuery;
import cn.tolim.brainid.communal.data.jpa.query.Query;
import cn.tolim.brainid.communal.data.jpa.service.IJpaService;
import cn.tolim.brainid.communal.data.jpa.support.JpaEntityMetadata;
import cn.tolim.brainid.communal.data.jpa.support.JpaRowMapper;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.io.Serializable;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.StringJoiner;

public class JpaServiceImpl<M extends IJpaMapper<T, ID>, T extends JpaEntity, ID extends Serializable>
        implements IJpaService<T, ID> {

    private M mapper;
    private JdbcTemplate jdbcTemplate;
    private SqlSessionTemplate sqlSessionTemplate;
    private final Class<M> mapperClass;
    private final Class<T> entityClass;

    public JpaServiceImpl() {
        Type superType = getClass().getGenericSuperclass();
        if (!(superType instanceof ParameterizedType parameterizedType)
                || parameterizedType.getRawType() != JpaServiceImpl.class) {
            throw new IllegalStateException(
                    getClass().getName() + " must directly extend JpaServiceImpl");
        }
        Type[] arguments = parameterizedType.getActualTypeArguments();
        this.mapperClass = cast(arguments[0]);
        this.entityClass = cast(arguments[1]);
    }

    @SuppressWarnings("unchecked")
    private static <X> Class<X> cast(Type type) {
        return (Class<X>) type;
    }

    public M getMapper() {
        if (mapper == null) {
            throw new IllegalStateException("Mapper has not been injected");
        }
        return mapper;
    }

    @Autowired
    public void setMapper(M mapper) {
        this.mapper = mapper;
    }

    @Autowired
    public void setJdbcTemplate(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Autowired
    public void setSqlSessionTemplate(SqlSessionTemplate sqlSessionTemplate) {
        this.sqlSessionTemplate = sqlSessionTemplate;
    }

    @Override
    @Deprecated
    public T get(ID id) {
        Objects.requireNonNull(id, "id must not be null");
        JpaEntityMetadata metadata = metadata();
        String column = metadata.idColumn().column();
        List<T> rows = jdbcTemplate.query(
                "select * from " + metadata.tableName() + " where " + column + " = ?",
                new JpaRowMapper<>(entityClass),
                id);
        return first(rows);
    }

    @Override
    public T get(ID id, ID partitionKey) {
        Objects.requireNonNull(id, "id must not be null");
        Objects.requireNonNull(partitionKey, "partitionKey must not be null");
        JpaEntityMetadata metadata = metadata();
        List<T> rows = jdbcTemplate.query(
                "select * from " + metadata.tableName()
                        + " where " + metadata.idColumn().column() + " = ?"
                        + " and " + partitionColumn(metadata) + " = ?",
                new JpaRowMapper<>(entityClass),
                id,
                partitionKey);
        return first(rows);
    }

    @Override
    public T get(T entity) {
        return first(query(entity));
    }

    @Override
    public T get(Query query) {
        return first(query(query));
    }

    @Override
    public T get(LambdaQuery<T> lambdaQuery) {
        return first(query(lambdaQuery));
    }

    @Override
    public List<T> query(T entity) {
        Objects.requireNonNull(entity, "entity must not be null");
        JpaEntityMetadata metadata = metadata();
        SqlAndArguments condition = entityCondition(metadata, entity);
        String sql = "select * from " + metadata.tableName() + condition.where();
        return jdbcTemplate.query(sql, new JpaRowMapper<>(entityClass), condition.arguments().toArray());
    }

    @Override
    public List<T> query(Query query) {
        Objects.requireNonNull(query, "query must not be null");
        return queryConditions(query.getConditions());
    }

    @Override
    public List<T> query(LambdaQuery<T> lambdaQuery) {
        Objects.requireNonNull(lambdaQuery, "lambdaQuery must not be null");
        return queryConditions(lambdaQuery.getConditions());
    }

    private List<T> queryConditions(List<Condition> conditions) {
        JpaEntityMetadata metadata = metadata();
        SqlAndArguments condition = conditionSql(metadata, conditions);
        String sql = "select * from " + metadata.tableName() + condition.where();
        return jdbcTemplate.query(sql, new JpaRowMapper<>(entityClass), condition.arguments().toArray());
    }

    @Override
    public JpaPageResults<T> fetchPageResults(T entity) {
        Objects.requireNonNull(entity, "entity must not be null");
        if (!(entity instanceof JpaPage page)) {
            throw new IllegalArgumentException("entity must extend JpaPage");
        }
        page.build();
        String statementId = mapperClass.getName() + ".fetchPageResults";
        List<T> rows;
        if (sqlSessionTemplate != null
                && sqlSessionTemplate.getConfiguration().hasStatement(statementId)) {
            rows = sqlSessionTemplate.selectList(statementId, entity);
        } else {
            rows = query(entity);
        }
        return pageResults(page, rows);
    }

    @Override
    public JpaPageResults<T> fetchPageResults(String mapperId, T entity) {
        Objects.requireNonNull(mapperId, "mapperId must not be null");
        Objects.requireNonNull(entity, "entity must not be null");
        if (!(entity instanceof JpaPage page)) {
            throw new IllegalArgumentException("entity must extend JpaPage");
        }
        page.build();
        if (sqlSessionTemplate == null) {
            throw new IllegalStateException("SqlSessionTemplate has not been injected");
        }
        String statementId = mapperClass.getName() + "." + mapperId;
        if (!sqlSessionTemplate.getConfiguration().hasStatement(statementId)) {
            throw new IllegalStateException("Missing mapper statement " + statementId);
        }
        return pageResults(page, sqlSessionTemplate.selectList(statementId, entity));
    }

    private JpaPageResults<T> pageResults(JpaPage page, List<T> rows) {
        List<T> safeRows = rows == null ? List.of() : rows;
        int start = Math.min(page.getStartRow(), safeRows.size());
        int end = Math.min(page.getEndRow(), safeRows.size());
        List<T> pageRows = safeRows.subList(start, end);
        return new JpaPageResults<>(
                page.getPageNumber(),
                page.getPageSize(),
                safeRows.size(),
                pageRows);
    }

    @Override
    public List<T> find(String filter, Object[] args, int[] argTypes) {
        Objects.requireNonNull(filter, "filter must not be null");
        JpaEntityMetadata metadata = metadata();
        String normalized = filter.trim();
        String where = normalized.regionMatches(true, 0, "where", 0, 5)
                ? " " + normalized
                : " where " + normalized;
        String sql = "select * from " + metadata.tableName() + where;
        if (args == null || args.length == 0) {
            return jdbcTemplate.query(sql, new JpaRowMapper<>(entityClass));
        }
        if (argTypes == null || argTypes.length != args.length) {
            throw new IllegalArgumentException("argTypes must match args");
        }
        return jdbcTemplate.query(sql, new JpaRowMapper<>(entityClass), args);
    }

    @Override
    public List<T> find(String filter) {
        return find(filter, null, null);
    }

    @Override
    public T findOne(String filter, Object[] args, int[] argTypes) {
        return first(find(filter, args, argTypes));
    }

    @Override
    public T findOne(String filter) {
        return first(find(filter));
    }

    @Override
    public T findById(ID id) {
        return get(id);
    }

    @Override
    public T findById(ID id, ID partitionKey) {
        return get(id, partitionKey);
    }

    @Override
    public List<T> findByIds(List<ID> idList) {
        Objects.requireNonNull(idList, "idList must not be null");
        if (idList.isEmpty()) {
            return List.of();
        }
        JpaEntityMetadata metadata = metadata();
        String placeholders = String.join(",", Collections.nCopies(idList.size(), "?"));
        String sql = "select * from " + metadata.tableName()
                + " where " + metadata.idColumn().column() + " in (" + placeholders + ")";
        return jdbcTemplate.query(sql, new JpaRowMapper<>(entityClass), idList.toArray());
    }

    @Override
    public List<T> findAll() {
        JpaEntityMetadata metadata = metadata();
        return jdbcTemplate.query(
                "select * from " + metadata.tableName(),
                new JpaRowMapper<>(entityClass));
    }

    @Override
    public boolean insert(T entity) {
        Objects.requireNonNull(entity, "entity must not be null");
        JpaEntityMetadata metadata = metadata();
        metadata.assignGeneratedId(entity);
        List<JpaEntityMetadata.ColumnMapping> values = new ArrayList<>();
        for (JpaEntityMetadata.ColumnMapping column : metadata.columns()) {
            if (column.read(entity) != null) {
                values.add(column);
            }
        }
        if (values.isEmpty()) {
            throw new IllegalStateException("No insertable columns for entity " + entityClass.getName());
        }
        StringJoiner columns = new StringJoiner(", ");
        StringJoiner placeholders = new StringJoiner(", ");
        List<Object> arguments = new ArrayList<>(values.size());
        for (JpaEntityMetadata.ColumnMapping value : values) {
            columns.add(value.column());
            placeholders.add("?");
            arguments.add(value.read(entity));
        }
        String sql = "insert into " + metadata.tableName()
                + " (" + columns + ") values (" + placeholders + ")";
        return jdbcTemplate.update(sql, arguments.toArray()) > 0;
    }

    @Override
    public boolean insertBatch(List<T> entities) {
        Objects.requireNonNull(entities, "entities must not be null");
        if (entities.isEmpty()) {
            throw new IllegalArgumentException("entities must not be empty");
        }
        for (T entity : entities) {
            if (!insert(entity)) {
                return false;
            }
        }
        return true;
    }

    @Override
    @Deprecated
    public boolean update(T entity) {
        return updateInternal(entity, null);
    }

    @Override
    public boolean update(T entity, ID partitionKey) {
        Objects.requireNonNull(partitionKey, "partitionKey must not be null");
        return updateInternal(entity, partitionKey);
    }

    private boolean updateInternal(T entity, ID partitionKey) {
        Objects.requireNonNull(entity, "entity must not be null");
        JpaEntityMetadata metadata = metadata();
        Object id = metadata.idColumn().read(entity);
        if (id == null || id.toString().isBlank()) {
            throw new IllegalArgumentException(
                    "Entity " + entityClass.getName() + " has no id for update");
        }
        StringJoiner assignments = new StringJoiner(", ");
        List<Object> arguments = new ArrayList<>();
        for (JpaEntityMetadata.ColumnMapping column : metadata.columns()) {
            if (column.id()) {
                continue;
            }
            Object value = column.read(entity);
            if (value != null) {
                assignments.add(column.column() + " = ?");
                arguments.add(value);
            }
        }
        if (arguments.isEmpty()) {
            throw new IllegalStateException("No updateable columns for entity " + entityClass.getName());
        }
        arguments.add(id);
        String sql = "update " + metadata.tableName()
                + " set " + assignments
                + " where " + metadata.idColumn().column() + " = ?";
        if (partitionKey != null) {
            sql += " and " + partitionColumn(metadata) + " = ?";
            arguments.add(partitionKey);
        }
        return jdbcTemplate.update(sql, arguments.toArray()) > 0;
    }

    @Override
    @Deprecated
    public boolean delete(ID id) {
        Objects.requireNonNull(id, "id must not be null");
        JpaEntityMetadata metadata = metadata();
        return jdbcTemplate.update(
                "delete from " + metadata.tableName()
                        + " where " + metadata.idColumn().column() + " = ?",
                id) > 0;
    }

    @Override
    public boolean delete(ID id, ID partitionKey) {
        Objects.requireNonNull(id, "id must not be null");
        Objects.requireNonNull(partitionKey, "partitionKey must not be null");
        JpaEntityMetadata metadata = metadata();
        return jdbcTemplate.update(
                "delete from " + metadata.tableName()
                        + " where " + metadata.idColumn().column() + " = ?"
                        + " and " + partitionColumn(metadata) + " = ?",
                id,
                partitionKey) > 0;
    }

    @Override
    public boolean deleteById(ID id) {
        return delete(id);
    }

    @Override
    public boolean delete(T entity) {
        Objects.requireNonNull(entity, "entity must not be null");
        return delete(castId(metadata().idColumn().read(entity)));
    }

    @Override
    @Deprecated
    public boolean deleteBatch(List<ID> idList) {
        Objects.requireNonNull(idList, "idList must not be null");
        if (idList.isEmpty()) {
            return false;
        }
        JpaEntityMetadata metadata = metadata();
        String placeholders = String.join(",", Collections.nCopies(idList.size(), "?"));
        return jdbcTemplate.update(
                "delete from " + metadata.tableName()
                        + " where " + metadata.idColumn().column() + " in (" + placeholders + ")",
                idList.toArray()) > 0;
    }

    @Override
    public boolean deleteBatch(List<ID> idList, ID partitionKey) {
        Objects.requireNonNull(idList, "idList must not be null");
        Objects.requireNonNull(partitionKey, "partitionKey must not be null");
        if (idList.isEmpty()) {
            return false;
        }
        JpaEntityMetadata metadata = metadata();
        String placeholders = String.join(",", Collections.nCopies(idList.size(), "?"));
        List<Object> arguments = new ArrayList<>(idList);
        arguments.add(partitionKey);
        return jdbcTemplate.update(
                "delete from " + metadata.tableName()
                        + " where " + metadata.idColumn().column() + " in (" + placeholders + ")"
                        + " and " + partitionColumn(metadata) + " = ?",
                arguments.toArray()) > 0;
    }

    @Override
    public boolean delete(Query query) {
        JpaEntityMetadata metadata = metadata();
        SqlAndArguments condition = conditionSql(metadata, query.getConditions());
        return jdbcTemplate.update(
                "delete from " + metadata.tableName() + condition.where(),
                condition.arguments().toArray()) > 0;
    }

    @Override
    public boolean delete(LambdaQuery<T> lambdaQuery) {
        JpaEntityMetadata metadata = metadata();
        SqlAndArguments condition = conditionSql(metadata, lambdaQuery.getConditions());
        return jdbcTemplate.update(
                "delete from " + metadata.tableName() + condition.where(),
                condition.arguments().toArray()) > 0;
    }

    @Override
    public long count(Query query) {
        JpaEntityMetadata metadata = metadata();
        SqlAndArguments condition = conditionSql(metadata, query.getConditions());
        Long count = jdbcTemplate.queryForObject(
                "select count(1) from " + metadata.tableName() + condition.where(),
                Long.class,
                condition.arguments().toArray());
        if (count == null) {
            throw new IllegalStateException("Database returned no count");
        }
        return count;
    }

    @Override
    public boolean existsById(ID id) {
        return get(id) != null;
    }

    protected Integer fetchCount(JpaPage entity, List<?> resultsList) {
        Objects.requireNonNull(entity, "entity must not be null");
        return JpaPageResults.parseRecords(resultsList);
    }

    private SqlAndArguments entityCondition(JpaEntityMetadata metadata, T entity) {
        List<String> clauses = new ArrayList<>();
        List<Object> arguments = new ArrayList<>();
        for (JpaEntityMetadata.ColumnMapping column : metadata.columns()) {
            Object value = column.read(entity);
            if (!isFilterValue(value)) {
                continue;
            }
            clauses.add(column.column() + " = ?");
            arguments.add(value);
        }
        return new SqlAndArguments(where(clauses), arguments);
    }

    private SqlAndArguments conditionSql(JpaEntityMetadata metadata, List<Condition> conditions) {
        List<String> clauses = new ArrayList<>();
        List<Object> arguments = new ArrayList<>();
        for (Condition condition : conditions) {
            if (condition.operator() == null) {
                continue;
            }
            if (condition.operator() == cn.tolim.brainid.communal.data.jpa.query.Operator.AND
                    || condition.operator() == cn.tolim.brainid.communal.data.jpa.query.Operator.OR) {
                throw new IllegalArgumentException("Compound conditions are not supported");
            }
            JpaEntityMetadata.ColumnMapping mapping = metadata.columnForProperty(condition.column());
            String column = mapping.column();
            switch (condition.operator()) {
                case EQ, NOT_EQ, GT, GE, LT, LE -> {
                    clauses.add(column + " " + operatorSql(condition.operator()) + " ?");
                    arguments.add(condition.value());
                }
                case LIKE -> {
                    clauses.add(column + " like ?");
                    arguments.add("%" + condition.value() + "%");
                }
                case IN, NOT_IN -> {
                    List<Object> values = condition.values();
                    if (values.isEmpty()) {
                        throw new IllegalArgumentException("IN conditions require at least one value");
                    }
                    String placeholders = String.join(",", Collections.nCopies(values.size(), "?"));
                    clauses.add(column + (condition.operator() == cn.tolim.brainid.communal.data.jpa.query.Operator.IN
                            ? " in (" : " not in (") + placeholders + ")");
                    arguments.addAll(values);
                }
                case IS_NULL -> clauses.add(column + " is null");
                case IS_NOT_NULL -> clauses.add(column + " is not null");
                default -> throw new IllegalArgumentException("Unknown operator " + condition.operator());
            }
        }
        return new SqlAndArguments(where(clauses), arguments);
    }

    private String operatorSql(cn.tolim.brainid.communal.data.jpa.query.Operator operator) {
        return switch (operator) {
            case EQ -> "=";
            case NOT_EQ -> "<>";
            case GT -> ">";
            case GE -> ">=";
            case LT -> "<";
            case LE -> "<=";
            default -> throw new IllegalArgumentException("Unsupported operator " + operator);
        };
    }

    private boolean isFilterValue(Object value) {
        if (value == null) {
            return false;
        }
        if (value instanceof String string) {
            return !string.isBlank();
        }
        if (value instanceof Number number) {
            return number.doubleValue() != 0;
        }
        if (value instanceof Boolean bool) {
            return bool;
        }
        return true;
    }

    private String where(List<String> clauses) {
        return clauses.isEmpty() ? "" : " where " + String.join(" and ", clauses);
    }

    private String partitionColumn(JpaEntityMetadata metadata) {
        for (JpaEntityMetadata.ColumnMapping column : metadata.columns()) {
            if (column.partitionKey()) {
                return column.column();
            }
        }
        throw new IllegalStateException(
                "Entity " + entityClass.getName() + " has no @PartitionKey field");
    }

    private T first(List<T> rows) {
        return rows.isEmpty() ? null : rows.getFirst();
    }

    private ID castId(Object id) {
        if (id == null) {
            throw new IllegalArgumentException("entity id must not be null");
        }
        return (ID) id;
    }

    private JpaEntityMetadata metadata() {
        return JpaEntityMetadata.of(entityClass);
    }

    private record SqlAndArguments(String where, List<Object> arguments) {
    }
}

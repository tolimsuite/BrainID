package cn.tolim.brainid.communal.data.jpa.support;

import cn.tolim.brainid.communal.core.id.generator.IdGeneratorFactory;
import cn.tolim.brainid.communal.data.jpa.annotations.PartitionKey;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

public final class JpaEntityMetadata {

    private static final ConcurrentMap<Class<?>, JpaEntityMetadata> CACHE = new ConcurrentHashMap<>();

    private final Class<?> entityClass;
    private final String tableName;
    private final List<ColumnMapping> columns;
    private final Map<String, ColumnMapping> byProperty;
    private final Map<String, ColumnMapping> byColumn;
    private final ColumnMapping idColumn;

    private JpaEntityMetadata(Class<?> entityClass) {
        this.entityClass = entityClass;
        this.tableName = resolveTableName(entityClass);
        this.columns = Collections.unmodifiableList(resolveColumns(entityClass));
        Map<String, ColumnMapping> propertyMap = new LinkedHashMap<>();
        Map<String, ColumnMapping> columnMap = new LinkedHashMap<>();
        ColumnMapping discoveredId = null;
        for (ColumnMapping mapping : columns) {
            propertyMap.put(normalize(mapping.field().getName()), mapping);
            columnMap.put(normalize(mapping.column()), mapping);
            if (mapping.id()) {
                if (discoveredId != null) {
                    throw new IllegalStateException(
                            "Entity " + entityClass.getName() + " declares multiple @Id fields");
                }
                discoveredId = mapping;
            }
        }
        if (discoveredId == null) {
            throw new IllegalStateException("Entity " + entityClass.getName() + " has no @Id field");
        }
        this.byProperty = Map.copyOf(propertyMap);
        this.byColumn = Map.copyOf(columnMap);
        this.idColumn = discoveredId;
    }

    public static JpaEntityMetadata of(Class<?> entityClass) {
        if (entityClass == null) {
            throw new IllegalArgumentException("entityClass must not be null");
        }
        return CACHE.computeIfAbsent(entityClass, JpaEntityMetadata::new);
    }

    private static String resolveTableName(Class<?> entityClass) {
        Entity entity = entityClass.getAnnotation(Entity.class);
        if (entity == null) {
            throw new IllegalStateException(
                    "Entity " + entityClass.getName() + " is missing @Entity");
        }
        Table table = entityClass.getAnnotation(Table.class);
        if (table != null && !table.name().isBlank()) {
            return table.name();
        }
        if (!entity.name().isBlank()) {
            return entity.name();
        }
        return entityClass.getSimpleName();
    }

    private static List<ColumnMapping> resolveColumns(Class<?> entityClass) {
        List<ColumnMapping> mappings = new ArrayList<>();
        for (Field field : entityClass.getDeclaredFields()) {
            int modifiers = field.getModifiers();
            if (Modifier.isStatic(modifiers) || Modifier.isTransient(modifiers)
                    || field.isAnnotationPresent(Transient.class)) {
                continue;
            }
            Column column = field.getAnnotation(Column.class);
            if (column == null) {
                continue;
            }
            String columnName = column.name().isBlank()
                    ? field.getName().toLowerCase(Locale.ROOT)
                    : column.name();
            field.setAccessible(true);
            mappings.add(new ColumnMapping(
                    field,
                    columnName,
                    field.isAnnotationPresent(Id.class),
                    field.isAnnotationPresent(PartitionKey.class)));
        }
        if (mappings.isEmpty()) {
            throw new IllegalStateException("Entity " + entityClass.getName() + " has no @Column fields");
        }
        return mappings;
    }

    public Class<?> entityClass() {
        return entityClass;
    }

    public String tableName() {
        return tableName;
    }

    public List<ColumnMapping> columns() {
        return columns;
    }

    public ColumnMapping idColumn() {
        return idColumn;
    }

    public ColumnMapping columnForProperty(String property) {
        ColumnMapping mapping = byProperty.get(normalize(property));
        if (mapping == null) {
            mapping = byColumn.get(normalize(property));
        }
        if (mapping == null) {
            throw new IllegalArgumentException(
                    "Unknown column " + property + " for entity " + entityClass.getName());
        }
        return mapping;
    }

    public ColumnMapping columnForLabel(String label) {
        return byColumn.get(normalize(label));
    }

    public void assignGeneratedId(Object entity) {
        Object current = idColumn.read(entity);
        if (current != null && !current.toString().isBlank()) {
            return;
        }
        String generated = new IdGeneratorFactory().generate();
        Class<?> type = idColumn.field().getType();
        if (type == String.class) {
            idColumn.write(entity, generated);
        } else if (type == Long.class || type == long.class) {
            idColumn.write(entity, Long.valueOf(generated));
        } else if (type == Integer.class || type == int.class) {
            idColumn.write(entity, Integer.valueOf(generated));
        } else {
            throw new IllegalStateException(
                    "Unsupported generated id type " + type.getName()
                            + " for entity " + entityClass.getName());
        }
    }

    public static String normalize(String value) {
        return value.toLowerCase(Locale.ROOT).replace("_", "");
    }

    public record ColumnMapping(Field field, String column, boolean id, boolean partitionKey) {

        public Object read(Object entity) {
            try {
                return field.get(entity);
            } catch (IllegalAccessException exception) {
                throw new IllegalStateException(
                        "Unable to read field " + field.getName() + " from " + entity.getClass().getName(),
                        exception);
            }
        }

        public void write(Object entity, Object value) {
            try {
                field.set(entity, value);
            } catch (IllegalAccessException exception) {
                throw new IllegalStateException(
                        "Unable to write field " + field.getName() + " on " + entity.getClass().getName(),
                        exception);
            }
        }
    }
}

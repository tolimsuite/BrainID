package cn.tolim.brainid.communal.data.common.support;

import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.datasource.unpooled.UnpooledDataSource;
import org.apache.ibatis.mapping.Environment;
import org.apache.ibatis.session.Configuration;
import org.apache.ibatis.session.SqlSessionFactory;
import org.apache.ibatis.session.SqlSessionFactoryBuilder;
import org.apache.ibatis.transaction.jdbc.JdbcTransactionFactory;
import cn.tolim.brainid.communal.data.jpa.IJpaMapper;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;

import java.io.InputStream;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class MapperXmlSmokeTest {

    private static final String MAPPER_RESOURCE_PATTERN =
            "classpath*:mapper/xml/postgresql/" + "*.xml";
    private static final String MAPPER_PACKAGE =
            "cn.tolim.brainid.communal.data";
    private static final String ENTITY_PACKAGE = "cn.tolim.brainid.communal.data";
    private static final Set<String> STATEMENT_ANNOTATIONS = Set.of(
            "org.apache.ibatis.annotations.Select",
            "org.apache.ibatis.annotations.Insert",
            "org.apache.ibatis.annotations.Update",
            "org.apache.ibatis.annotations.Delete",
            "org.apache.ibatis.annotations.SelectProvider",
            "org.apache.ibatis.annotations.InsertProvider",
            "org.apache.ibatis.annotations.UpdateProvider",
            "org.apache.ibatis.annotations.DeleteProvider");

    @Test
    void everyMapperXmlLoadsAndMatchesJavaInterfaces() throws Exception {
        Configuration configuration = loadMappers();
        SqlSessionFactory sqlSessionFactory =
                new SqlSessionFactoryBuilder().build(configuration);

        assertThat(sqlSessionFactory.getConfiguration().getMappedStatementNames()).isNotEmpty();
        assertEveryDeclaredMapperMethodHasStatement(configuration);
        assertEveryXmlStatementHasMapperMethod(configuration);
    }

    private Configuration loadMappers() throws Exception {
        Configuration configuration = new Configuration();
        configuration.setEnvironment(new Environment(
                "mapper-xml-smoke-test",
                new JdbcTransactionFactory(),
                new UnpooledDataSource()));
        configuration.getTypeAliasRegistry().registerAliases(ENTITY_PACKAGE);

        PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver();
        Resource[] mapperResources = resolver.getResources(MAPPER_RESOURCE_PATTERN);
        assertThat(mapperResources).isNotEmpty();
        for (Resource resource : mapperResources) {
            try (InputStream input = resource.getInputStream()) {
                XMLMapperBuilder parser = new XMLMapperBuilder(
                        input,
                        configuration,
                        resource.getDescription(),
                        configuration.getSqlFragments());
                parser.parse();
            }
        }
        return configuration;
    }

    private void assertEveryDeclaredMapperMethodHasStatement(Configuration configuration)
            throws Exception {
        List<String> missing = new ArrayList<>();
        for (Class<?> mapperType : mapperInterfaces()) {
            for (Method method : mapperType.getDeclaredMethods()) {
                if (method.isSynthetic()
                        || method.isBridge()
                        || method.isDefault()
                        || Modifier.isStatic(method.getModifiers())
                        || hasStatementAnnotation(method)) {
                    continue;
                }
                String statementId = mapperType.getName() + "." + method.getName();
                if (!configuration.hasStatement(statementId)) {
                    missing.add(statementId);
                }
            }
        }
        assertThat(missing).isEmpty();
    }

    private void assertEveryXmlStatementHasMapperMethod(Configuration configuration)
            throws Exception {
        List<String> orphanStatements = new ArrayList<>();
        for (String statementId : configuration.getMappedStatementNames()) {
            int separator = statementId.lastIndexOf('.');
            if (separator < 0) {
                continue;
            }
            String mapperName = statementId.substring(0, separator);
            String methodName = statementId.substring(separator + 1);
            Class<?> mapperType = Class.forName(mapperName);
            boolean methodExists = false;
            for (Method method : mapperType.getMethods()) {
                if (method.getName().equals(methodName)) {
                    methodExists = true;
                    break;
                }
            }
            if (!methodExists) {
                orphanStatements.add(statementId);
            }
        }
        assertThat(orphanStatements).isEmpty();
    }

    private List<Class<?>> mapperInterfaces() throws Exception {
        PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver();
        Resource[] classResources = resolver.getResources(
                "classpath*:" + MAPPER_PACKAGE.replace('.', '/') + "/" + "**/" + "*.class");
        List<Class<?>> mapperTypes = new ArrayList<>();
        for (Resource resource : classResources) {
            String fileName = resource.getFilename();
            if (fileName == null || "package-info.class".equals(fileName)
                    || fileName.contains("$")) {
                continue;
            }
            String resourcePath = resource.getURL().getPath();
            int classesIndex = resourcePath.indexOf("/classes/java/main/");
            if (classesIndex < 0) {
                continue;
            }
            String className = resourcePath.substring(
                    classesIndex + "/classes/java/main/".length());
            className = className.substring(0, className.length() - ".class".length())
                    .replace('/', '.');
            Class<?> candidate = Class.forName(className);
            if (candidate != IJpaMapper.class
                    && candidate.isInterface()
                    && IJpaMapper.class.isAssignableFrom(candidate)) {
                mapperTypes.add(candidate);
            }
        }
        return mapperTypes;
    }

    private boolean hasStatementAnnotation(Method method) {
        for (java.lang.annotation.Annotation annotation : method.getAnnotations()) {
            if (STATEMENT_ANNOTATIONS.contains(annotation.annotationType().getName())) {
                return true;
            }
        }
        return false;
    }
}

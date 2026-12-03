package cn.tolim.brainid.communal.data.jpa.autoconfigure;

import cn.tolim.brainid.communal.data.jpa.IJpaMapper;
import org.apache.ibatis.session.SqlSessionFactory;
import org.mybatis.spring.SqlSessionFactoryBean;
import org.mybatis.spring.SqlSessionTemplate;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.AutoConfigureAfter;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnSingleCandidate;
import org.springframework.context.annotation.Bean;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;

import javax.sql.DataSource;
import java.io.IOException;

@AutoConfiguration
@AutoConfigureAfter(name = "org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration")
@ConditionalOnClass({SqlSessionFactory.class, SqlSessionFactoryBean.class})
@ConditionalOnSingleCandidate(DataSource.class)
@MapperScan(
        basePackages = "cn.tolim.brainid.communal.data",
        markerInterface = IJpaMapper.class,
        sqlSessionTemplateRef = "sqlSessionTemplate")
public class DataJpaAutoConfiguration {

    @Bean(name = "sqlSessionFactory")
    @ConditionalOnMissingBean(SqlSessionFactory.class)
    SqlSessionFactory sqlSessionFactory(
            DataSource dataSource,
            @Value("${mybatis.type-aliases-package:cn.tolim.brainid.communal.data}") String typeAliasesPackage,
            @Value("${mybatis.mapper-locations:classpath*:/mapper/xml/postgresql/*.xml}") String mapperLocations)
            throws IOException {
        PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver();
        Resource[] resources = resolver.getResources(mapperLocations);
        SqlSessionFactoryBean factoryBean = new SqlSessionFactoryBean();
        factoryBean.setDataSource(dataSource);
        factoryBean.setTypeAliasesPackage(typeAliasesPackage);
        factoryBean.setMapperLocations(resources);
        try {
            return factoryBean.getObject();
        } catch (Exception exception) {
            throw new IllegalStateException("Unable to create MyBatis SqlSessionFactory", exception);
        }
    }

    @Bean
    @ConditionalOnMissingBean
    SqlSessionTemplate sqlSessionTemplate(SqlSessionFactory sqlSessionFactory) {
        return new SqlSessionTemplate(sqlSessionFactory);
    }
}

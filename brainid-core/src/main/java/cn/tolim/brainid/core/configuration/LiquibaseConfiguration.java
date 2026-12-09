package cn.tolim.brainid.core.configuration;

import java.io.Serializable;
import java.util.Arrays;
import javax.sql.DataSource;
import liquibase.integration.spring.SpringLiquibase;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.beans.factory.support.BeanDefinitionRegistry;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.DefaultResourceLoader;

@Configuration
public class LiquibaseConfiguration implements Serializable {

  @Bean
  public static BeanFactoryPostProcessor liquibaseDependsOnPostProcessor() {
    return beanFactory -> {
      if (beanFactory instanceof BeanDefinitionRegistry registry
          && registry.containsBeanDefinition("entityManagerFactory")) {
        BeanDefinition definition = registry.getBeanDefinition("entityManagerFactory");
        String[] dependsOn = definition.getDependsOn();
        String[] merged =
            dependsOn == null
                ? new String[] {"brainIdLiquibase"}
                : Arrays.copyOf(dependsOn, dependsOn.length + 1);
        merged[merged.length - 1] = "brainIdLiquibase";
        definition.setDependsOn(merged);
      }
    };
  }

  @Bean
  public SpringLiquibase brainIdLiquibase(DataSource dataSource) {
    SpringLiquibase liquibase = new SpringLiquibase();
    liquibase.setChangeLog("classpath*:db/brainid-changelog-master.xml");
    liquibase.setDataSource(dataSource);
    liquibase.setShouldRun(true);
    liquibase.setResourceLoader(new DefaultResourceLoader());
    liquibase.setDatabaseChangeLogTable("brainid_changelog_table");
    liquibase.setDatabaseChangeLogLockTable("brainid_changelog_lock_table");
    return liquibase;
  }
}

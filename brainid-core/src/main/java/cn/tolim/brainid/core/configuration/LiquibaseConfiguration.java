package cn.tolim.brainid.core.configuration;

import java.io.Serializable;
import javax.sql.DataSource;
import liquibase.integration.spring.SpringLiquibase;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.DefaultResourceLoader;

@Configuration
public class LiquibaseConfiguration implements Serializable {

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

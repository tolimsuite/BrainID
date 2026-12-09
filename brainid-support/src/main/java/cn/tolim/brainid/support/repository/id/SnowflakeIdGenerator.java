package cn.tolim.brainid.support.repository.id;

import cn.tolim.brainid.support.snowflake.Snowflake;
import java.io.Serializable;
import java.util.Properties;
import org.hibernate.HibernateException;
import org.hibernate.MappingException;
import org.hibernate.engine.spi.SharedSessionContractImplementor;
import org.hibernate.id.IdentifierGenerator;
import org.hibernate.service.ServiceRegistry;
import org.hibernate.type.Type;

public class SnowflakeIdGenerator implements IdentifierGenerator {

  private final Snowflake SNOWFLAKE = new Snowflake();
  private Type type;

  public SnowflakeIdGenerator() {}

  @Override
  public void configure(Type type, Properties params, ServiceRegistry serviceRegistry)
      throws MappingException {
    this.type = type;
  }

  @Override
  public Serializable generate(SharedSessionContractImplementor session, Object object)
      throws HibernateException {

    long id = SNOWFLAKE.nextId();
    if (type.getReturnedClass() == String.class) {
      return String.valueOf(id);
    }
    return id;
  }
}

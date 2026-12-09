package cn.tolim.brainid.mgt.initializer;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.Ordered;

public abstract class AbstractSystemInitializer implements ApplicationRunner, Ordered {

  @Override
  public void run(ApplicationArguments args) {
    init();
  }

  public abstract void init() throws InitializationException;
}

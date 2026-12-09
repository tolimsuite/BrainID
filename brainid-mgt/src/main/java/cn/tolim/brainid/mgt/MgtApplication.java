package cn.tolim.brainid.mgt;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication(scanBasePackages = "cn.tolim.brainid")
public class MgtApplication {

  public static void main(String[] args) {
    SpringApplication.run(MgtApplication.class, args);
  }
}

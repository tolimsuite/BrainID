package cn.tolim.brainid.uc;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication(scanBasePackages = "cn.tolim.brainid")
public class UcApplication {

  public static void main(String[] args) {
    SpringApplication.run(UcApplication.class, args);
  }
}

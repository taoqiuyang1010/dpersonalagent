package com.deepersonal.deepersonal.server.app;

import org.apache.ibatis.annotations.Mapper;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/** Boot entry point for the Deepersonal enterprise server. */
@SpringBootApplication(scanBasePackages = "com.deepersonal.deepersonal.server")
@MapperScan(basePackages = "com.deepersonal.deepersonal.server", annotationClass = Mapper.class)
public class ServerApplication {

  /**
   * Starts the server.
   *
   * @param args command-line arguments
   */
  public static void main(String[] args) {
    SpringApplication.run(ServerApplication.class, args);
  }
}

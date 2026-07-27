package top.codeflux.resumeMate;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.EnableAsync;

/**
 * @author qht
 * @date 2026/5/15
 */
@SpringBootApplication
@EnableScheduling
@EnableAsync
public class ResumeMateApplication {
    public static void main(String[] args) {
        SpringApplication.run(ResumeMateApplication.class, args);
    }
}

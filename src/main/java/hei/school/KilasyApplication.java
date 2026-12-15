package hei.school;

import java.time.Clock;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

import hei.school.domain.LatePenaltyPolicy;
import hei.school.domain.StandardPenaltyPolicy;

@SpringBootApplication
public class KilasyApplication {

    public static void main(String[] args) {
        SpringApplication.run(KilasyApplication.class, args);
    }

    /** Single time source, so tests can pin "now". */
    @Bean
    public Clock clock() {
        return Clock.systemDefaultZone();
    }

    /** The one penalty rule, so a different one is a bean swap. */
    @Bean
    public LatePenaltyPolicy latePenaltyPolicy() {
        return new StandardPenaltyPolicy();
    }
}

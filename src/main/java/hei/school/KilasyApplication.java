package hei.school;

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

    /** The one penalty rule, so a different one is a bean swap. */
    @Bean
    public LatePenaltyPolicy latePenaltyPolicy() {
        return new StandardPenaltyPolicy();
    }
}

package hei.school.config;

import java.time.Clock;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import hei.school.domain.LatePenaltyPolicy;
import hei.school.domain.StandardPenaltyPolicy;

/** Beans the application needs that are not components themselves. */
@Configuration
public class ApplicationConfig {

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

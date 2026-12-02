package co.edu.unicauca.piedraazul.agenda.configuration;

import java.time.Clock;
import java.time.ZoneId;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ClinicClockConfiguration {

    @Bean
    public Clock clinicClock() {
        return Clock.system(
                ZoneId.of("America/Bogota")
        );
    }
}
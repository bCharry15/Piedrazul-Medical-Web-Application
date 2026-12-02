package co.edu.unicauca.piedraazul.agenda.appointments.internal.domain.service;

import java.time.Clock;
import java.time.LocalDateTime;

public final class CancellationRule {

    private CancellationRule() {
    }

    public static boolean allows(
            LocalDateTime appointment,
            Clock clock,
            int minimumHours) {

        LocalDateTime minimumAllowed =
                LocalDateTime.now(clock)
                        .plusHours(minimumHours);

        return !appointment.isBefore(minimumAllowed);
    }
}
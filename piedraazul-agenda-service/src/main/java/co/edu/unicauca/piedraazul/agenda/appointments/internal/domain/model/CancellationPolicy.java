package co.edu.unicauca.piedraazul.agenda.appointments.internal.domain.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "cancellation_policy")
public class CancellationPolicy {

    public static final long POLICY_ID = 1L;
    public static final int DEFAULT_MINIMUM_HOURS = 48;

    @Id
    private Long id = POLICY_ID;

    @Column(nullable = false)
    private Integer minimumHours = DEFAULT_MINIMUM_HOURS;

    public CancellationPolicy() {
    }

    public Long getId() {
        return id;
    }

    public Integer getMinimumHours() {
        return minimumHours;
    }

    public void setMinimumHours(Integer minimumHours) {
        this.minimumHours = minimumHours;
    }
}
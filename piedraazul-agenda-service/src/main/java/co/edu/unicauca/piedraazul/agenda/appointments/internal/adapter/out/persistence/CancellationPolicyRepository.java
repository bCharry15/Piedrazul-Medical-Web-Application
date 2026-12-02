package co.edu.unicauca.piedraazul.agenda.appointments.internal.adapter.out.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import co.edu.unicauca.piedraazul.agenda.appointments.internal.domain.model.CancellationPolicy;

public interface CancellationPolicyRepository
        extends JpaRepository<CancellationPolicy, Long> {
}
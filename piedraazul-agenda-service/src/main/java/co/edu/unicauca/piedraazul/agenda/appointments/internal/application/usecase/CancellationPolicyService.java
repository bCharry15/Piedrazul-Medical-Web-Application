package co.edu.unicauca.piedraazul.agenda.appointments.internal.application.usecase;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import co.edu.unicauca.piedraazul.agenda.appointments.internal.adapter.out.persistence.CancellationPolicyRepository;
import co.edu.unicauca.piedraazul.agenda.appointments.internal.domain.model.CancellationPolicy;

@Service
public class CancellationPolicyService {

    private final CancellationPolicyRepository repository;

    public CancellationPolicyService(
            CancellationPolicyRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public int minimumHours() {
        return repository
                .findById(CancellationPolicy.POLICY_ID)
                .map(CancellationPolicy::getMinimumHours)
                .orElse(CancellationPolicy.DEFAULT_MINIMUM_HOURS);
    }

    @Transactional
    public int update(int hours) {
        if (hours < 0) {
            throw new IllegalArgumentException(
                    "El plazo no puede ser negativo."
            );
        }

        CancellationPolicy policy = repository
                .findById(CancellationPolicy.POLICY_ID)
                .orElseGet(CancellationPolicy::new);

        policy.setMinimumHours(hours);

        return repository
                .saveAndFlush(policy)
                .getMinimumHours();
    }
}
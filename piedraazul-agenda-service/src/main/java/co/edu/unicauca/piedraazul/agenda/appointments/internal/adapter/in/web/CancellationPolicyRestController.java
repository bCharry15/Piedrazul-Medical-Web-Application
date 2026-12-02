package co.edu.unicauca.piedraazul.agenda.appointments.internal.adapter.in.web;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import co.edu.unicauca.piedraazul.agenda.appointments.internal.application.usecase.CancellationPolicyService;
import co.edu.unicauca.piedraazul.agenda.appointments.internal.domain.model.CancellationReason;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

@RestController
@RequestMapping("/api/cancellation-policy")
public class CancellationPolicyRestController {

    private final CancellationPolicyService service;

    public CancellationPolicyRestController(
            CancellationPolicyService service) {
        this.service = service;
    }

    public record UpdatePolicyRequest(
            @NotNull
            @Min(0)
            @Max(2147483647L)
            @Digits(integer = 10, fraction = 0)
            BigDecimal minimumHours
    ) {
    }

    public record PolicyResponse(
            int minimumHours,
            List<String> reasons
    ) {
    }

    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public PolicyResponse get() {
        return response(service.minimumHours());
    }

    @PutMapping
    @PreAuthorize("hasRole('ADMIN')")
    public PolicyResponse update(
            @Valid @RequestBody UpdatePolicyRequest request) {

        int hours = request.minimumHours().intValueExact();

        return response(service.update(hours));
    }

    private PolicyResponse response(int hours) {
        List<String> reasons = Arrays.stream(
                        CancellationReason.values()
                )
                .map(Enum::name)
                .toList();

        return new PolicyResponse(hours, reasons);
    }
}
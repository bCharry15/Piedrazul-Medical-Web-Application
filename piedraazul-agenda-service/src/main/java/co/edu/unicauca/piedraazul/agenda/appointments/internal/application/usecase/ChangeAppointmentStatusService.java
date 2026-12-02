package co.edu.unicauca.piedraazul.agenda.appointments.internal.application.usecase;

import java.time.Clock;
import java.util.HashMap;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import co.edu.unicauca.piedraazul.agenda.appointments.internal.application.dto.ChangeAppointmentStatusRequest;
import co.edu.unicauca.piedraazul.agenda.appointments.internal.application.port.in.ChangeAppointmentStatusUseCase;
import co.edu.unicauca.piedraazul.agenda.appointments.internal.application.port.out.FindAppointmentsPort;
import co.edu.unicauca.piedraazul.agenda.appointments.internal.domain.model.Appointment;
import co.edu.unicauca.piedraazul.agenda.appointments.internal.domain.model.AppointmentStatus;
import co.edu.unicauca.piedraazul.agenda.appointments.internal.domain.model.CancellationReason;
import co.edu.unicauca.piedraazul.agenda.appointments.internal.domain.service.AppointmentStatusStateService;
import co.edu.unicauca.piedraazul.agenda.appointments.internal.domain.service.CancellationRule;
import jakarta.transaction.Transactional;

@Service
public class ChangeAppointmentStatusService
        implements ChangeAppointmentStatusUseCase {

    private final AppointmentStatusStateService appointmentStatusStateService;
    private final FindAppointmentsPort findAppointmentsPort;
    private final CancellationPolicyService cancellationPolicy;
    private final Clock clinicClock;

    public ChangeAppointmentStatusService(
            FindAppointmentsPort findAppointmentsPort,
            AppointmentStatusStateService appointmentStatusStateService,
            CancellationPolicyService cancellationPolicy,
            Clock clinicClock) {

        this.findAppointmentsPort = findAppointmentsPort;
        this.appointmentStatusStateService = appointmentStatusStateService;
        this.cancellationPolicy = cancellationPolicy;
        this.clinicClock = clinicClock;
    }

    @Override
    @Transactional
    public Map<String, Object> changeStatus(
            Long appointmentId,
            ChangeAppointmentStatusRequest request) {

        validateIdAppointment(appointmentId);
        validateRequest(request);

        Appointment appointment = findAppointmentsPort
                .findById(appointmentId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "No existe una cita con id: " + appointmentId
                ));

        AppointmentStatus newStatus =
                convertStatus(request.getStatus());

        validatePatientAccess(appointment, newStatus);

        validateStatusChange(
                appointment.getStatus(),
                newStatus
        );

        String effectiveNotes = request.getNotes();

        if (newStatus == AppointmentStatus.CANCELADA) {
            effectiveNotes = resolveCancellationReason(request);

            if (effectiveNotes == null || effectiveNotes.isBlank()) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Debe proporcionar un motivo para cancelar la cita."
                );
            }

            validateCancellationAnticipation(appointment);
        }

        AppointmentStatus previousStatus = appointment.getStatus();

        appointment.setStatus(newStatus);

        if (effectiveNotes != null && !effectiveNotes.isBlank()) {
            appointment.setNotes(
                    buildStatusChangeNotes(
                            appointment.getNotes(),
                            previousStatus,
                            newStatus,
                            effectiveNotes
                    )
            );
        }

        Appointment updatedAppointment =
                findAppointmentsPort.save(appointment);

        Map<String, Object> response =
                convertAppointmentToMap(updatedAppointment);

        response.put(
                "mensaje",
                "Estado de la cita actualizado correctamente."
        );

        response.put("statusAnterior", previousStatus.name());
        response.put("statusNuevo", newStatus.name());

        return response;
    }

    private void validateIdAppointment(Long appointmentId) {
        if (appointmentId == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "El id de la cita es obligatorio."
            );
        }
    }

    private void validateRequest(
            ChangeAppointmentStatusRequest request) {

        if (request == null
                || request.getStatus() == null
                || request.getStatus().trim().isEmpty()) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "El nuevo estado de la cita es obligatorio."
            );
        }
    }

    private AppointmentStatus convertStatus(String status) {
        try {
            return AppointmentStatus.valueOf(
                    status.trim().toUpperCase()
            );
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Estado inválido. Valores permitidos: "
                            + "CONFIRMADA, ATENDIDA, CANCELADA, "
                            + "NO_VINO, COMPLETADA."
            );
        }
    }

    private boolean isPatient() {
        var authentication = SecurityContextHolder
                .getContext()
                .getAuthentication();

        return authentication != null
                && authentication.getAuthorities()
                        .stream()
                        .anyMatch(authority ->
                                "ROLE_PATIENT".equals(
                                        authority.getAuthority()
                                )
                        );
    }

    private void validatePatientAccess(
            Appointment appointment,
            AppointmentStatus newStatus) {

        if (!isPatient()) {
            return;
        }

        var authentication = SecurityContextHolder
                .getContext()
                .getAuthentication();

        String username = null;

        if (authentication instanceof JwtAuthenticationToken token) {
            username = token.getToken()
                    .getClaimAsString("preferred_username");
        }

        if (username == null
                || !username.equals(
                        appointment.getPatient().getUsername()
                )
                || newStatus != AppointmentStatus.CANCELADA) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Solo puede cancelar citas de su propio perfil de paciente."
            );
        }
    }

    private void validateStatusChange(
            AppointmentStatus currentStatus,
            AppointmentStatus newStatus) {

        if (newStatus == AppointmentStatus.PROGRAMADA
                || newStatus == AppointmentStatus.PENDIENTE) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "No se permite devolver una cita a estado "
                            + "PROGRAMADA o PENDIENTE desde este endpoint."
            );
        }

        if (currentStatus == AppointmentStatus.ATENDIDA
                || currentStatus == AppointmentStatus.COMPLETADA
                || currentStatus == AppointmentStatus.CANCELADA
                || currentStatus == AppointmentStatus.NO_VINO) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "La cita ya está en un estado final "
                            + "y no puede ser modificada."
            );
        }

        if (newStatus != AppointmentStatus.CONFIRMADA
                && newStatus != AppointmentStatus.ATENDIDA
                && newStatus != AppointmentStatus.COMPLETADA
                && newStatus != AppointmentStatus.CANCELADA
                && newStatus != AppointmentStatus.NO_VINO) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Estado no permitido para cambio de cita."
            );
        }
    }

    private String resolveCancellationReason(
            ChangeAppointmentStatusRequest request) {

        String code = request.getCancellationReason();

        if (code == null || code.isBlank()) {
            if (isPatient()) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Seleccione un motivo: Viaje, Salud, Trabajo u Otro."
                );
            }

            // Conserva el flujo de observaciones del personal.
            return request.getNotes();
        }

        CancellationReason reason;

        try {
            reason = CancellationReason.valueOf(code);
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Motivo inválido. Seleccione Viaje, Salud, Trabajo u Otro."
            );
        }

        if (reason == CancellationReason.OTRO) {
            if (request.getNotes() == null
                    || request.getNotes().isBlank()) {

                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Debe escribir el motivo cuando selecciona Otro."
                );
            }

            return reason.getLabel()
                    + ": "
                    + request.getNotes().trim();
        }

        return reason.getLabel();
    }

    private void validateCancellationAnticipation(
            Appointment appointment) {

        int hours = cancellationPolicy.minimumHours();

        boolean allowed = CancellationRule.allows(
                appointment.getDate()
                        .atTime(appointment.getTime()),
                clinicClock,
                hours
        );

        if (!allowed) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "La cita solo puede cancelarse con al menos "
                            + hours
                            + " horas de anticipación."
            );
        }
    }

    private String buildStatusChangeNotes(
            String currentNotes,
            AppointmentStatus previousStatus,
            AppointmentStatus newStatus,
            String newNotes) {

        String baseNotes = currentNotes == null
                ? ""
                : currentNotes.trim();

        String changeText =
                "Cambio de estado de "
                        + previousStatus.name()
                        + " a "
                        + newStatus.name()
                        + ". Observación: "
                        + newNotes.trim();

        if (baseNotes.isBlank()) {
            return changeText;
        }

        return baseNotes + " | " + changeText;
    }

    private Map<String, Object> convertAppointmentToMap(
            Appointment appointment) {

        Map<String, Object> response = new HashMap<>();

        response.put("id", appointment.getId());
        response.put("patientId", appointment.getPatient().getId());
        response.put("patient", appointment.getPatient().getFullName());
        response.put("document", appointment.getPatient().getDocumentNumber());
        response.put("doctorId", appointment.getDoctor().getId());
        response.put("doctor", appointment.getDoctor().getFullName());
        response.put("date", appointment.getDate());
        response.put("time", appointment.getTime());
        response.put("status", appointment.getStatus().name());
        response.put("notes", appointment.getNotes());

        return response;
    }
}
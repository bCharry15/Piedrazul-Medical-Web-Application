package co.edu.unicauca.piedraazul.agenda.appointments.internal.application.usecase;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.server.ResponseStatusException;

import co.edu.unicauca.piedraazul.agenda.appointments.internal.application.dto.ChangeAppointmentStatusRequest;
import co.edu.unicauca.piedraazul.agenda.appointments.internal.application.port.out.FindAppointmentsPort;
import co.edu.unicauca.piedraazul.agenda.appointments.internal.domain.model.Appointment;
import co.edu.unicauca.piedraazul.agenda.appointments.internal.domain.model.AppointmentStatus;
import co.edu.unicauca.piedraazul.agenda.appointments.internal.domain.model.CancellationReason;
import co.edu.unicauca.piedraazul.agenda.appointments.internal.domain.service.AppointmentStatusStateService;
import co.edu.unicauca.piedraazul.agenda.doctors.internal.domain.model.Doctor;
import co.edu.unicauca.piedraazul.agenda.patients.internal.domain.model.Patient;

class CancellationReasonValidationTest {

    private FindAppointmentsPort appointments;
    private CancellationPolicyService policy;
    private ChangeAppointmentStatusService service;
    private Appointment appointment;

    @BeforeEach
    void setUp() {
        appointments = mock(FindAppointmentsPort.class);
        policy = mock(CancellationPolicyService.class);

        Clock clock = Clock.fixed(
                Instant.parse("2026-12-02T15:00:00Z"),
                ZoneId.of("America/Bogota")
        );

        service = new ChangeAppointmentStatusService(
                appointments,
                mock(AppointmentStatusStateService.class),
                policy,
                clock
        );

        Jwt jwt = Jwt.withTokenValue("test-token")
                .header("alg", "none")
                .subject("patient-id")
                .claim("preferred_username", "paciente-cr01")
                .build();

        SecurityContextHolder.getContext().setAuthentication(
                new JwtAuthenticationToken(
                        jwt,
                        List.of(
                                new SimpleGrantedAuthority(
                                        "ROLE_PATIENT"
                                )
                        )
                )
        );

        Patient patient = new Patient();
        patient.setUsername("paciente-cr01");
        patient.setFirstNames("Paciente");
        patient.setLastNames("Prueba");

        Doctor doctor = new Doctor();
        doctor.setFullName("Profesional de prueba");

        LocalDateTime date =
                LocalDateTime.now(clock).plusHours(72);

        appointment = new Appointment();
        appointment.setPatient(patient);
        appointment.setDoctor(doctor);
        appointment.setDate(date.toLocalDate());
        appointment.setTime(date.toLocalTime());
        appointment.setStatus(AppointmentStatus.PROGRAMADA);
        appointment.setNotes("Observación original");

        when(appointments.findById(1L))
                .thenReturn(Optional.of(appointment));

        when(appointments.save(appointment))
                .thenReturn(appointment);

        when(policy.minimumHours()).thenReturn(48);
    }

    @AfterEach
    void clearAuthentication() {
        SecurityContextHolder.clearContext();
    }

    @ParameterizedTest
    @ValueSource(strings = {"VIAJE", "SALUD", "TRABAJO"})
    void acceptsListedReasons(String reason) {
        service.changeStatus(
                1L,
                request(reason, "")
        );

        assertEquals(
                AppointmentStatus.CANCELADA,
                appointment.getStatus()
        );

        assertTrue(
                appointment.getNotes()
                        .startsWith("Observación original |")
        );

        assertTrue(
                appointment.getNotes().contains(
                        CancellationReason.valueOf(reason)
                                .getLabel()
                )
        );

        verify(appointments).save(appointment);
    }

    @Test
    void acceptsOtherWithDescription() {
        service.changeStatus(
                1L,
                request("OTRO", "  Motivo personal  ")
        );

        assertEquals(
                AppointmentStatus.CANCELADA,
                appointment.getStatus()
        );

        assertTrue(
                appointment.getNotes()
                        .endsWith("Otro: Motivo personal")
        );
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void rejectsOtherWithoutDescription(String notes) {
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.changeStatus(
                        1L,
                        request("OTRO", notes)
                )
        );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );

        assertEquals(
                AppointmentStatus.PROGRAMADA,
                appointment.getStatus()
        );

        verify(appointments, never()).save(any());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "MOTIVO_INVENTADO"})
    void rejectsMissingOrInvalidCategory(String reason) {
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.changeStatus(
                        1L,
                        request(reason, "Texto libre")
                )
        );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );

        verify(appointments, never()).save(any());
    }

    @Test
    void rejectsCancellingAnotherPatientsAppointment() {
        appointment.getPatient()
                .setUsername("otro-paciente");

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.changeStatus(
                        1L,
                        request("SALUD", "")
                )
        );

        assertEquals(
                HttpStatus.FORBIDDEN,
                exception.getStatusCode()
        );

        verify(appointments, never()).save(any());
    }

    @Test
    void rejectsPatientMarkingAnAppointmentAsAttended() {
        ChangeAppointmentStatusRequest request =
                request("SALUD", "");

        request.setStatus("ATENDIDA");

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.changeStatus(1L, request)
        );

        assertEquals(
                HttpStatus.FORBIDDEN,
                exception.getStatusCode()
        );

        verify(appointments, never()).save(any());
    }

    private ChangeAppointmentStatusRequest request(
            String reason,
            String notes) {

        ChangeAppointmentStatusRequest request =
                new ChangeAppointmentStatusRequest();

        request.setStatus("CANCELADA");
        request.setCancellationReason(reason);
        request.setNotes(notes);

        return request;
    }
}
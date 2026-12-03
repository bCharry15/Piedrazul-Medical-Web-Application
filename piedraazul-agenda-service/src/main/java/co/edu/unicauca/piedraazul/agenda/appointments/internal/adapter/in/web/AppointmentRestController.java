package co.edu.unicauca.piedraazul.agenda.appointments.internal.adapter.in.web;import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import co.edu.unicauca.piedraazul.agenda.appointments.internal.application.dto.AppointmentResponse;
import co.edu.unicauca.piedraazul.agenda.appointments.internal.application.dto.AppointmentsByDoctorDateResponse;
import co.edu.unicauca.piedraazul.agenda.appointments.internal.application.dto.ChangeAppointmentStatusRequest;
import co.edu.unicauca.piedraazul.agenda.appointments.internal.application.dto.CreateAppointmentCommand;
import co.edu.unicauca.piedraazul.agenda.appointments.internal.application.dto.CreateAppointmentResponse;
import co.edu.unicauca.piedraazul.agenda.appointments.internal.application.dto.RescheduleAppointmentRequest;
import co.edu.unicauca.piedraazul.agenda.appointments.internal.application.export.AppointmentExporter;
import co.edu.unicauca.piedraazul.agenda.appointments.internal.application.export.AppointmentExporterFactory;
import co.edu.unicauca.piedraazul.agenda.appointments.internal.application.port.in.ChangeAppointmentStatusUseCase;
import co.edu.unicauca.piedraazul.agenda.appointments.internal.application.port.in.CreateAppointmentUseCase;
import co.edu.unicauca.piedraazul.agenda.appointments.internal.application.port.in.GetAppointmentsByDoctorDateUseCase;
import co.edu.unicauca.piedraazul.agenda.appointments.internal.application.port.in.GetPatientAppointmentsUseCase;
import co.edu.unicauca.piedraazul.agenda.appointments.internal.application.port.in.GetReschedulingHistoryUseCase;
import co.edu.unicauca.piedraazul.agenda.appointments.internal.application.port.in.RescheduleAppointmentUseCase;
import co.edu.unicauca.piedraazul.agenda.doctors.internal.adapter.out.persistence.DoctorRepository;
import co.edu.unicauca.piedraazul.agenda.doctors.internal.domain.model.Doctor;

@RestController
@RequestMapping("/api/appointments")
public class AppointmentRestController {

    private final GetAppointmentsByDoctorDateUseCase getAppointmentsByDoctorDateUseCase;
    private final CreateAppointmentUseCase createAppointmentUseCase;
    private final GetPatientAppointmentsUseCase getAppointmentsPatientUseCase;
    private final ChangeAppointmentStatusUseCase changeAppointmentStatusUseCase;
    private final RescheduleAppointmentUseCase rescheduleAppointmentUseCase;
    private final GetReschedulingHistoryUseCase getReschedulingHistoryUseCase;
    private final DoctorRepository doctorRepository;
    private final AppointmentExporterFactory appointmentExporterFactory;

    public AppointmentRestController(
            GetAppointmentsByDoctorDateUseCase getAppointmentsByDoctorDateUseCase,
            CreateAppointmentUseCase createAppointmentUseCase,
            GetPatientAppointmentsUseCase getAppointmentsPatientUseCase,
            ChangeAppointmentStatusUseCase changeAppointmentStatusUseCase,
            RescheduleAppointmentUseCase rescheduleAppointmentUseCase,
            GetReschedulingHistoryUseCase getReschedulingHistoryUseCase,
            DoctorRepository doctorRepository,
            AppointmentExporterFactory appointmentExporterFactory) {

        this.getAppointmentsByDoctorDateUseCase =
                getAppointmentsByDoctorDateUseCase;

        this.createAppointmentUseCase = createAppointmentUseCase;

        this.getAppointmentsPatientUseCase = getAppointmentsPatientUseCase;

        this.changeAppointmentStatusUseCase = changeAppointmentStatusUseCase;

        this.rescheduleAppointmentUseCase = rescheduleAppointmentUseCase;

        this.getReschedulingHistoryUseCase = getReschedulingHistoryUseCase;

        this.doctorRepository = doctorRepository;

        this.appointmentExporterFactory = appointmentExporterFactory;
    }

    @GetMapping
    @ResponseStatus(HttpStatus.OK)
    public AppointmentsByDoctorDateResponse listByDoctorAndDate(
            @RequestParam Long doctorId,
            @RequestParam
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {

        return getAppointmentsByDoctorDateUseCase.get(doctorId, date);
    }

    @GetMapping("/patient/{documentNumber}")
    @ResponseStatus(HttpStatus.OK)
    public List<AppointmentResponse> listByPatient(
            @PathVariable String documentNumber) {

        return getAppointmentsPatientUseCase.getByDocumentNumber(
                documentNumber);
    }

    /**
     * CR-02: exportación mediante estrategias.
     *
     * Formatos: csv, xlsx y pdf.
     * Si no se indica formato, se conserva CSV como valor predeterminado.
     * Se mantienen las rutas /export y /exportar.
     */
    @GetMapping(value = {"/export", "/exportar"})
    public ResponseEntity<byte[]> exportAppointmentsByDoctorAndDate(
            @RequestParam Long doctorId,
            @RequestParam
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(defaultValue = "csv") String format) {

        AppointmentExporter exporter =
                appointmentExporterFactory.get(format);

        AppointmentsByDoctorDateResponse response =
                getAppointmentsByDoctorDateUseCase.get(doctorId, date);

        byte[] content = exporter.export(response.getAppointments());

        String fileName = "appointments_doctor_"
                + doctorId
                + "_"
                + date
                + "."
                + exporter.fileExtension();

        return ResponseEntity.ok()
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"" + fileName + "\"")
                .contentType(
                        MediaType.parseMediaType(exporter.contentType()))
                .body(content);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CreateAppointmentResponse createAppointment(
            @RequestBody CreateAppointmentCommand command) {

        return createAppointmentUseCase.createAppointment(command);
    }

    @PutMapping("/{id}/status")
    public ResponseEntity<Map<String, Object>> changeAppointmentStatus(
            @PathVariable Long id,
            @RequestBody ChangeAppointmentStatusRequest request) {

        return ResponseEntity.ok(
                changeAppointmentStatusUseCase.changeStatus(id, request));
    }

    @PutMapping("/{id}/reschedule")
    public ResponseEntity<Map<String, Object>> rescheduleAppointment(
            @PathVariable Long id,
            @RequestBody RescheduleAppointmentRequest request,
            @AuthenticationPrincipal Jwt jwt,
            Authentication authentication) {

        Long requesterDoctorId = null;

        if (hasRole(authentication, "ROLE_DOCTOR")) {
            Doctor doctor = requireActiveDoctor(jwt);
            requesterDoctorId = doctor.getId();

            // Registra al médico autenticado como responsable.
            request.setResponsible(doctor.getFullName());
        }

        return ResponseEntity.ok(
                rescheduleAppointmentUseCase.reschedule(
                        id,
                        request,
                        requesterDoctorId));
    }

    @GetMapping("/{id}/history-reschedulings")
    @ResponseStatus(HttpStatus.OK)
    public List<Map<String, Object>> listReschedulingHistory(
            @PathVariable Long id) {

        return getReschedulingHistoryUseCase.getByAppointmentId(id);
    }

    private boolean hasRole(
            Authentication authentication,
            String role) {

        return authentication != null
                && authentication.getAuthorities()
                        .stream()
                        .anyMatch(authority ->
                                role.equals(authority.getAuthority()));
    }

    private Doctor requireActiveDoctor(Jwt jwt) {
        String username = jwt == null
                ? null
                : jwt.getClaimAsString("preferred_username");

        if (username == null || username.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Usuario sin perfil médico activo");
        }

        return doctorRepository
                .findByUserUsernameAndActiveTrue(username)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "Usuario sin perfil médico activo"));
    }
}
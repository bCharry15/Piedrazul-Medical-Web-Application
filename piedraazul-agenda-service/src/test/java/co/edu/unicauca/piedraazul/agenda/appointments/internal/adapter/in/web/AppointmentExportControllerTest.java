package co.edu.unicauca.piedraazul.agenda.appointments.internal.adapter.in.web;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import co.edu.unicauca.piedraazul.agenda.appointments.internal.application.dto.AppointmentResponse;
import co.edu.unicauca.piedraazul.agenda.appointments.internal.application.dto.AppointmentsByDoctorDateResponse;
import co.edu.unicauca.piedraazul.agenda.appointments.internal.application.export.AppointmentExporterFactory;
import co.edu.unicauca.piedraazul.agenda.appointments.internal.application.export.CsvAppointmentExporter;
import co.edu.unicauca.piedraazul.agenda.appointments.internal.application.export.ExcelAppointmentExporter;
import co.edu.unicauca.piedraazul.agenda.appointments.internal.application.export.PdfAppointmentExporter;
import co.edu.unicauca.piedraazul.agenda.appointments.internal.application.port.in.GetAppointmentsByDoctorDateUseCase;

class AppointmentExportControllerTest {

    private static final LocalDate DATE = LocalDate.of(2026, 12, 7);

    private GetAppointmentsByDoctorDateUseCase useCase;
    private AppointmentsByDoctorDateResponse response;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        useCase = mock(GetAppointmentsByDoctorDateUseCase.class);
        response = mock(AppointmentsByDoctorDateResponse.class);

        AppointmentExporterFactory factory = new AppointmentExporterFactory(
                List.of(
                        new CsvAppointmentExporter(),
                        new ExcelAppointmentExporter(),
                        new PdfAppointmentExporter()));

        AppointmentRestController controller = new AppointmentRestController(
                useCase,
                null,
                null,
                null,
                null,
                null,
                null,
                factory);

        // Prueba el contrato HTTP y los exportadores.
        // La autorización se comprobará por separado.
        mvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    private void configureAppointment() {
        AppointmentResponse appointment = new AppointmentResponse(
                1L,
                10L,
                "María Pérez",
                20L,
                "Jhoiner Puentes",
                DATE,
                LocalTime.of(9, 45),
                "PROGRAMADA",
                "Control; \"especial\"\nSegunda línea");

        when(useCase.get(20L, DATE)).thenReturn(response);
        when(response.getAppointments()).thenReturn(List.of(appointment));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "/api/appointments/export",
            "/api/appointments/exportar"
    })
    void preservesTheOriginalCsvWhenFormatIsOmitted(String path)
            throws Exception {

        configureAppointment();

        String expected = "\uFEFFsep=;\r\n"
                + "ID Appointment;Patient;Doctor;Date;Time;Status;Notes\r\n"
                + "1;María Pérez;Jhoiner Puentes;2026-12-07;09:45;"
                + "PROGRAMADA;\"Control; \"\"especial\"\"\nSegunda línea\"\r\n";

        mvc.perform(get(path)
                        .param("doctorId", "20")
                        .param("date", DATE.toString()))
                .andExpect(status().isOk())
                .andExpect(header().string(
                        HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\""
                                + "appointments_doctor_20_2026-12-07.csv\""))
                .andExpect(content().contentType("text/csv;charset=UTF-8"))
                .andExpect(content().bytes(
                        expected.getBytes(StandardCharsets.UTF_8)));

        verify(useCase).get(20L, DATE);
    }

    @ParameterizedTest
    @CsvSource({
            "csv, text/csv;charset=UTF-8",
            "xlsx, application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            "pdf, application/pdf"
    })
    void selectsTheRequestedFormat(String format, String contentType)
            throws Exception {

        configureAppointment();

        mvc.perform(get("/api/appointments/export")
                        .param("doctorId", "20")
                        .param("date", DATE.toString())
                        .param("format", format))
                .andExpect(status().isOk())
                .andExpect(content().contentType(contentType))
                .andExpect(header().string(
                        HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\""
                                + "appointments_doctor_20_2026-12-07."
                                + format + "\""));

        verify(useCase).get(20L, DATE);
    }

    @Test
    void rejectsUnknownFormatsBeforeQueryingAppointments()
            throws Exception {

        mvc.perform(get("/api/appointments/export")
                        .param("doctorId", "20")
                        .param("date", DATE.toString())
                        .param("format", "exe"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(useCase);
    }

    @Test
    void exportsCsvHeadersWhenThereAreNoAppointments()
            throws Exception {

        when(useCase.get(20L, DATE)).thenReturn(response);
        when(response.getAppointments()).thenReturn(List.of());

        String expected = "\uFEFFsep=;\r\n"
                + "ID Appointment;Patient;Doctor;Date;Time;Status;Notes\r\n";

        mvc.perform(get("/api/appointments/export")
                        .param("doctorId", "20")
                        .param("date", DATE.toString()))
                .andExpect(status().isOk())
                .andExpect(content().bytes(
                        expected.getBytes(StandardCharsets.UTF_8)));
    }
}
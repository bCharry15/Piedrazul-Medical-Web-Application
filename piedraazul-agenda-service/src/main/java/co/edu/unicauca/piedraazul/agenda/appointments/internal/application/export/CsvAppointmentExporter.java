package co.edu.unicauca.piedraazul.agenda.appointments.internal.application.export;

import java.nio.charset.StandardCharsets;
import java.util.List;

import org.springframework.stereotype.Component;

import co.edu.unicauca.piedraazul.agenda.appointments.internal.application.dto.AppointmentResponse;

@Component
public class CsvAppointmentExporter implements AppointmentExporter {

    @Override
    public String format() {
        return "csv";
    }

    @Override
    public String fileExtension() {
        return "csv";
    }

    @Override
    public String contentType() {
        return "text/csv; charset=UTF-8";
    }

    @Override
    public byte[] export(List<AppointmentResponse> appointments) {
        StringBuilder csv = new StringBuilder();

        // Conserva el BOM y el separador del CSV existente.
        csv.append('\uFEFF');
        csv.append("sep=;\r\n");

        csv.append(
                "ID Appointment;"
                        + "Patient;"
                        + "Doctor;"
                        + "Date;"
                        + "Time;"
                        + "Status;"
                        + "Notes\r\n");

        for (AppointmentResponse appointment : appointments) {
            csv.append(appointment.getId()).append(';');

            csv.append(escapeCsv(appointment.getPatient())).append(';');

            csv.append(escapeCsv(appointment.getDoctor())).append(';');

            csv.append(appointment.getDate()).append(';');

            csv.append(appointment.getTime()).append(';');

            csv.append(escapeCsv(appointment.getStatus())).append(';');

            csv.append(escapeCsv(appointment.getNotes())).append("\r\n");
        }

        return csv.toString().getBytes(StandardCharsets.UTF_8);
    }

    private String escapeCsv(String value) {
        if (value == null) {
            return "";
        }

        String escapedValue = value.replace("\"", "\"\"");

        if (escapedValue.contains(";")
                || escapedValue.contains("\"")
                || escapedValue.contains("\n")
                || escapedValue.contains("\r")) {
            return "\"" + escapedValue + "\"";
        }

        return escapedValue;
    }
}
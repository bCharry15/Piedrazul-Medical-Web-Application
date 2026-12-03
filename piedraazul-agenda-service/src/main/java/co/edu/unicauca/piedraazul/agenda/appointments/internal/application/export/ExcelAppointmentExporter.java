package co.edu.unicauca.piedraazul.agenda.appointments.internal.application.export;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;

import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Component;

import co.edu.unicauca.piedraazul.agenda.appointments.internal.application.dto.AppointmentResponse;

@Component
public class ExcelAppointmentExporter implements AppointmentExporter {

    private static final String[] HEADERS = {
            "ID Appointment",
            "Patient",
            "Doctor",
            "Date",
            "Time",
            "Status",
            "Notes"
    };

    @Override
    public String format() {
        return "xlsx";
    }

    @Override
    public String fileExtension() {
        return "xlsx";
    }

    @Override
    public String contentType() {
        return "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
    }

    @Override
    public byte[] export(List<AppointmentResponse> appointments) {
        try (XSSFWorkbook workbook = new XSSFWorkbook();
                ByteArrayOutputStream output = new ByteArrayOutputStream()) {

            Sheet sheet = workbook.createSheet("Appointments");

            Font headerFont = workbook.createFont();
            headerFont.setBold(true);

            CellStyle headerStyle = workbook.createCellStyle();
            headerStyle.setFont(headerFont);

            Row header = sheet.createRow(0);

            for (int column = 0; column < HEADERS.length; column++) {
                header.createCell(column).setCellValue(HEADERS[column]);
                header.getCell(column).setCellStyle(headerStyle);
            }

            int rowIndex = 1;

            for (AppointmentResponse appointment : appointments) {
                Row row = sheet.createRow(rowIndex++);

                // Se escriben como texto para conservar los valores
                // y evitar que observaciones se interpreten como fórmulas.
                String[] values = {
                        String.valueOf(appointment.getId()),
                        text(appointment.getPatient()),
                        text(appointment.getDoctor()),
                        String.valueOf(appointment.getDate()),
                        String.valueOf(appointment.getTime()),
                        text(appointment.getStatus()),
                        text(appointment.getNotes())
                };

                for (int column = 0; column < values.length; column++) {
                    row.createCell(column).setCellValue(values[column]);
                }
            }

            sheet.createFreezePane(0, 1);

            // Anchos explícitos: funcionan también en servidores
            // sin interfaz gráfica ni fuentes del sistema.
            int[] widths = {20, 30, 30, 14, 12, 20, 60};

            for (int column = 0; column < widths.length; column++) {
                sheet.setColumnWidth(column, widths[column] * 256);
            }

            workbook.write(output);
            return output.toByteArray();

        } catch (IOException exception) {
            throw new UncheckedIOException(
                    "No se pudo generar el archivo Excel",
                    exception);
        }
    }

    private String text(String value) {
        return value == null ? "" : value;
    }
}
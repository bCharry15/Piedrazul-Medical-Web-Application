package co.edu.unicauca.piedraazul.agenda.appointments.internal.application.export;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

import co.edu.unicauca.piedraazul.agenda.appointments.internal.application.dto.AppointmentResponse;

class ExcelAppointmentExporterTest {

    private final ExcelAppointmentExporter exporter =
            new ExcelAppointmentExporter();

    @Test
    void exportsTheSameColumnsAndValuesAsCsv() throws Exception {
        AppointmentResponse appointment = new AppointmentResponse(
                1L,
                10L,
                "María Pérez",
                20L,
                "Jhoiner Puentes",
                LocalDate.of(2026, 12, 7),
                LocalTime.of(9, 45),
                "PROGRAMADA",
                "Control; observación \"especial\"\nSegunda línea");

        byte[] result = exporter.export(List.of(appointment));

        assertTrue(result.length > 0);

        try (XSSFWorkbook workbook = new XSSFWorkbook(
                new ByteArrayInputStream(result))) {

            Row header = workbook.getSheetAt(0).getRow(0);
            Row row = workbook.getSheetAt(0).getRow(1);

            String[] expectedHeaders = {
                    "ID Appointment", "Patient", "Doctor",
                    "Date", "Time", "Status", "Notes"
            };

            String[] expectedValues = {
                    "1", "María Pérez", "Jhoiner Puentes",
                    "2026-12-07", "09:45", "PROGRAMADA",
                    "Control; observación \"especial\"\nSegunda línea"
            };

            assertEquals(7, header.getPhysicalNumberOfCells());
            assertEquals(7, row.getPhysicalNumberOfCells());

            for (int column = 0; column < expectedHeaders.length; column++) {
                assertEquals(
                        expectedHeaders[column],
                        header.getCell(column).getStringCellValue());

                assertEquals(
                        expectedValues[column],
                        row.getCell(column).getStringCellValue());
            }
        }
    }

    @Test
    void exportsHeadersWhenThereAreNoAppointments() throws Exception {
        byte[] result = exporter.export(List.of());

        try (XSSFWorkbook workbook = new XSSFWorkbook(
                new ByteArrayInputStream(result))) {

            assertEquals(1, workbook.getSheetAt(0).getPhysicalNumberOfRows());
            assertEquals(
                    "ID Appointment",
                    workbook.getSheetAt(0).getRow(0)
                            .getCell(0).getStringCellValue());
        }
    }

    @Test
    void preservesFormulaLikeNotesAsText() throws Exception {
        AppointmentResponse appointment = new AppointmentResponse();
        appointment.setId(1L);
        appointment.setDate(LocalDate.of(2026, 12, 7));
        appointment.setTime(LocalTime.of(9, 45));
        appointment.setNotes("=1+1");

        byte[] result = exporter.export(List.of(appointment));

        try (XSSFWorkbook workbook = new XSSFWorkbook(
                new ByteArrayInputStream(result))) {

            Row row = workbook.getSheetAt(0).getRow(1);

            assertEquals(CellType.STRING, row.getCell(6).getCellType());
            assertEquals("=1+1", row.getCell(6).getStringCellValue());
            assertEquals("", row.getCell(1).getStringCellValue());
        }
    }
}
package co.edu.unicauca.piedraazul.agenda.appointments.internal.application.export;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;

import co.edu.unicauca.piedraazul.agenda.appointments.internal.application.dto.AppointmentResponse;

class PdfAppointmentExporterTest {

    private final PdfAppointmentExporter exporter =
            new PdfAppointmentExporter();

    @Test
    void exportsColumnsAndAppointmentValues() throws Exception {
        AppointmentResponse appointment = appointment(
                "Control; \"especial\"");

        byte[] result = exporter.export(List.of(appointment));

        try (PDDocument document = Loader.loadPDF(result)) {
            String text = new PDFTextStripper().getText(document);

            for (String column : List.of(
                    "ID Appointment",
                    "Patient",
                    "Doctor",
                    "Date",
                    "Time",
                    "Status",
                    "Notes")) {
                assertTrue(text.contains(column), column);
            }

            for (String value : List.of(
                    "María Pérez",
                    "Jhoiner Puentes",
                    "2026-12-07",
                    "09:45",
                    "PROGRAMADA",
                    "Control; \"especial\"")) {
                assertTrue(text.contains(value), value);
            }

            assertEquals(1, document.getNumberOfPages());
        }
    }

    @Test
    void exportsAnEmptyListWithHeaders() throws Exception {
        byte[] result = exporter.export(List.of());

        try (PDDocument document = Loader.loadPDF(result)) {
            String text = new PDFTextStripper().getText(document);

            assertEquals(1, document.getNumberOfPages());
            assertTrue(text.contains("ID Appointment"));
            assertTrue(text.contains("Notes"));
            assertTrue(text.contains("PiedraAzul"));
        }
    }

    @Test
    void continuesLongNotesOnAdditionalPagesWithoutDroppingTheEnd()
            throws Exception {

        AppointmentResponse appointment = appointment(
                "Detalle de seguimiento. ".repeat(800)
                        + "\nFIN_DEL_REGISTRO");

        byte[] result = exporter.export(List.of(appointment));

        try (PDDocument document = Loader.loadPDF(result)) {
            assertTrue(document.getNumberOfPages() > 1);

            PDFTextStripper stripper = new PDFTextStripper();
            String completeText = stripper.getText(document);

            assertTrue(completeText.contains("FIN_DEL_REGISTRO"));

            for (int page = 1; page <= document.getNumberOfPages(); page++) {
                stripper.setStartPage(page);
                stripper.setEndPage(page);

                String pageText = stripper.getText(document);

                assertTrue(pageText.contains("ID Appointment"));
                assertTrue(pageText.contains("Notes"));
            }
        }
    }

    private AppointmentResponse appointment(String notes) {
        return new AppointmentResponse(
                1L,
                10L,
                "María Pérez",
                20L,
                "Jhoiner Puentes",
                LocalDate.of(2026, 12, 7),
                LocalTime.of(9, 45),
                "PROGRAMADA",
                notes);
    }
}
package co.edu.unicauca.piedraazul.agenda.appointments.internal.application.export;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType0Font;
import org.springframework.stereotype.Component;

import co.edu.unicauca.piedraazul.agenda.appointments.internal.application.dto.AppointmentResponse;

@Component
public class PdfAppointmentExporter implements AppointmentExporter {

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
        return "pdf";
    }

    @Override
    public String fileExtension() {
        return "pdf";
    }

    @Override
    public String contentType() {
        return "application/pdf";
    }

    @Override
    public byte[] export(List<AppointmentResponse> appointments) {
        try (PDDocument document = new PDDocument();
                ByteArrayOutputStream output = new ByteArrayOutputStream();
                InputStream fontStream = PDDocument.class.getResourceAsStream(
                        "/org/apache/pdfbox/resources/ttf/LiberationSans-Regular.ttf")) {

            if (fontStream == null) {
                throw new IOException("No se encontró la fuente del PDF");
            }

            PDFont font = PDType0Font.load(document, fontStream);

            try (TableWriter table = new TableWriter(document, font)) {
                table.startPage();

                for (AppointmentResponse appointment : appointments) {
                    table.writeRow(new String[] {
                            String.valueOf(appointment.getId()),
                            text(appointment.getPatient()),
                            text(appointment.getDoctor()),
                            String.valueOf(appointment.getDate()),
                            String.valueOf(appointment.getTime()),
                            text(appointment.getStatus()),
                            text(appointment.getNotes())
                    });
                }
            }

            document.save(output);
            return output.toByteArray();

        } catch (IOException exception) {
            throw new UncheckedIOException(
                    "No se pudo generar el archivo PDF",
                    exception);
        }
    }

    private String text(String value) {
        return value == null ? "" : value;
    }

    /**
     * Cada exportación crea su propio escritor.
     * No comparte documentos ni posiciones entre solicitudes.
     */
    private static final class TableWriter implements AutoCloseable {

        private static final float MARGIN = 32;
        private static final float FONT_SIZE = 8;
        private static final float LINE_HEIGHT = 11;
        private static final float PADDING = 4;

        private final PDDocument document;
        private final PDFont font;
        private final PDRectangle pageSize;
        private final float[] widths;

        private PDPageContentStream stream;
        private float y;

        private TableWriter(PDDocument document, PDFont font) {
            this.document = document;
            this.font = font;

            this.pageSize = new PDRectangle(
                    PDRectangle.A4.getHeight(),
                    PDRectangle.A4.getWidth());

            float availableWidth = pageSize.getWidth() - 2 * MARGIN;

            float[] proportions = {
                    0.09f, 0.15f, 0.15f, 0.11f,
                    0.08f, 0.13f, 0.29f
            };

            this.widths = new float[proportions.length];

            for (int column = 0; column < proportions.length; column++) {
                widths[column] = availableWidth * proportions[column];
            }
        }

        private void startPage() throws IOException {
            close();

            PDPage page = new PDPage(pageSize);
            document.addPage(page);

            stream = new PDPageContentStream(document, page);
            stream.setLineWidth(0.4f);

            y = pageSize.getHeight() - MARGIN;

            drawText(
                    "PiedraAzul - Agenda de citas",
                    MARGIN,
                    y,
                    13);

            y -= 24;

            List<List<String>> headers = wrapCells(HEADERS);
            int headerLines = maxLines(headers);

            drawFragment(headers, 0, headerLines);
        }

        private void writeRow(String[] values) throws IOException {
            List<List<String>> cells = wrapCells(values);
            int totalLines = maxLines(cells);
            int offset = 0;

            // Una observación extensa puede continuar en otra página.
            while (offset < totalLines) {
                int availableLines = (int) Math.floor(
                        (y - MARGIN - 2 * PADDING) / LINE_HEIGHT);

                if (availableLines < 1) {
                    startPage();
                    continue;
                }

                int fragmentLines = Math.min(
                        availableLines,
                        totalLines - offset);

                drawFragment(cells, offset, fragmentLines);
                offset += fragmentLines;
            }
        }

        private List<List<String>> wrapCells(String[] values)
                throws IOException {

            List<List<String>> cells = new ArrayList<>();

            for (int column = 0; column < values.length; column++) {
                cells.add(wrap(
                        values[column],
                        widths[column] - 2 * PADDING));
            }

            return cells;
        }

        private List<String> wrap(String value, float maxWidth)
                throws IOException {

            List<String> lines = new ArrayList<>();

            String normalized = value
                    .replace("\r\n", "\n")
                    .replace('\r', '\n')
                    .replace("\t", "    ");

            for (String paragraph : normalized.split("\n", -1)) {
                StringBuilder line = new StringBuilder();

                for (int index = 0; index < paragraph.length();) {
                    int codePoint = paragraph.codePointAt(index);
                    String character = new String(Character.toChars(codePoint));

                    String candidate = line.toString() + character;

                    float candidateWidth = font.getStringWidth(candidate)
                            / 1000f * FONT_SIZE;

                    if (candidateWidth > maxWidth && line.length() > 0) {
                        lines.add(line.toString());
                        line.setLength(0);
                    }

                    line.append(character);
                    index += Character.charCount(codePoint);
                }

                lines.add(line.toString());
            }

            return lines;
        }

        private int maxLines(List<List<String>> cells) {
            return cells.stream()
                    .mapToInt(List::size)
                    .max()
                    .orElse(1);
        }

        private void drawFragment(
                List<List<String>> cells,
                int offset,
                int lineCount) throws IOException {

            float height = lineCount * LINE_HEIGHT + 2 * PADDING;
            float x = MARGIN;

            for (int column = 0; column < cells.size(); column++) {
                stream.addRect(x, y - height, widths[column], height);
                stream.stroke();

                List<String> lines = cells.get(column);

                for (int line = 0; line < lineCount; line++) {
                    int sourceIndex = offset + line;

                    if (sourceIndex < lines.size()) {
                        drawText(
                                lines.get(sourceIndex),
                                x + PADDING,
                                y - PADDING - FONT_SIZE
                                        - line * LINE_HEIGHT,
                                FONT_SIZE);
                    }
                }

                x += widths[column];
            }

            y -= height;
        }

        private void drawText(
                String value,
                float x,
                float baseline,
                float size) throws IOException {

            if (value.isEmpty()) {
                return;
            }

            stream.beginText();
            stream.setFont(font, size);
            stream.newLineAtOffset(x, baseline);
            stream.showText(value);
            stream.endText();
        }

        @Override
        public void close() throws IOException {
            if (stream != null) {
                stream.close();
                stream = null;
            }
        }
    }
}
package co.edu.unicauca.piedraazul.agenda.appointments.internal.application.export;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

@Component
public class AppointmentExporterFactory {

    private final Map<String, AppointmentExporter> exporters;

    public AppointmentExporterFactory(List<AppointmentExporter> strategies) {
        Map<String, AppointmentExporter> registered = new HashMap<>();

        for (AppointmentExporter strategy : strategies) {
            String key = strategy.format().toLowerCase(Locale.ROOT);

            if (registered.putIfAbsent(key, strategy) != null) {
                throw new IllegalStateException(
                        "Formato de exportación duplicado: " + key);
            }
        }

        this.exporters = Map.copyOf(registered);
    }

    public AppointmentExporter get(String format) {
        String key = format == null
                ? "csv"
                : format.trim().toLowerCase(Locale.ROOT);

        AppointmentExporter exporter = exporters.get(key);

        if (exporter == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Formato de exportación no soportado: " + key);
        }

        return exporter;
    }
}
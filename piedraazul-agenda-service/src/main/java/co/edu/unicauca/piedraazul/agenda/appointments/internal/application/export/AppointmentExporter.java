package co.edu.unicauca.piedraazul.agenda.appointments.internal.application.export;

import java.util.List;

import co.edu.unicauca.piedraazul.agenda.appointments.internal.application.dto.AppointmentResponse;

/**
 * Estrategia para exportar un mismo listado de citas
 * en diferentes formatos.
 */
public interface AppointmentExporter {

    String format();

    String fileExtension();

    String contentType();

    byte[] export(List<AppointmentResponse> appointments);
}
package co.edu.unicauca.piedraazul.agenda.appointments.internal.domain.model;

public enum CancellationReason {

    VIAJE("Viaje"),
    SALUD("Salud"),
    TRABAJO("Trabajo"),
    OTRO("Otro");

    private final String label;

    CancellationReason(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
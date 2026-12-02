package co.edu.unicauca.piedraazul.agenda.appointments.internal.application.dto;

public class ChangeAppointmentStatusRequest {

    private String status;
    private String notes;
    private String cancellationReason;

    public ChangeAppointmentStatusRequest() {
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    public String getCancellationReason() {
        return cancellationReason;
    }

    public void setCancellationReason(String cancellationReason) {
        this.cancellationReason = cancellationReason;
    }
}
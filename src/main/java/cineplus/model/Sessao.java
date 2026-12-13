package cineplus.model;

import java.time.LocalTime;
public record Sessao(Integer id, Filme filme, int sala, LocalTime horario, String status) {

    public static final String STATUS_DISPONIVEL = "Disponível";
    public static final String STATUS_CANCELADA = "Cancelada";

    public String rotuloSala() {
        return String.format("Sala %02d", sala);
    }
    public boolean jaIniciada(LocalTime agora) {
        return !horario.isAfter(agora);
    }
    public boolean estaCancelada() {
        return STATUS_CANCELADA.equalsIgnoreCase(status);
    }
}

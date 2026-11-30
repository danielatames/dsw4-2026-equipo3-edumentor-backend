package cr.ac.ucr.edumentor.dto;

import jakarta.validation.constraints.NotNull;

public record EstadoDisponibilidadRequest(@NotNull Boolean activo) {
}

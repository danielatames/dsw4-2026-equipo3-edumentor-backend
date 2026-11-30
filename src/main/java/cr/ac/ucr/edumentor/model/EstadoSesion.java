package cr.ac.ucr.edumentor.model;

public enum EstadoSesion {
    SOLICITADA,
    ACEPTADA,
    RECHAZADA,
    CANCELADA,
    EN_CURSO,
    CONCLUIDA,
    EVALUADA;

    public boolean puedePasarA(EstadoSesion destino) {
        return switch (this) {
            case SOLICITADA -> destino == ACEPTADA || destino == RECHAZADA || destino == CANCELADA;
            case ACEPTADA -> destino == EN_CURSO || destino == CANCELADA;
            case EN_CURSO -> destino == CONCLUIDA;
            case CONCLUIDA -> destino == EVALUADA;
            case RECHAZADA, CANCELADA, EVALUADA -> false;
        };
    }

  
    public boolean ocupaHorario() {
        return this == SOLICITADA || this == ACEPTADA || this == EN_CURSO;
    }
}

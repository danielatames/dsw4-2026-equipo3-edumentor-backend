package cr.ac.ucr.edumentor.dto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDateTime;
import java.util.Set;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import cr.ac.ucr.edumentor.model.Modalidad;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;

/**
 * Prueba las validaciones del DTO de solicitud, en especial que la modalidad
 * sea obligatoria. No levanta Spring: usa el validador de Jakarta directamente.
 */
class SesionRequestValidacionTest {

    private static final LocalDateTime FECHA = LocalDateTime.of(2026, 11, 23, 8, 0);

    private static ValidatorFactory fabrica;
    private static Validator validador;

    @BeforeAll
    static void preparar() {
        fabrica = Validation.buildDefaultValidatorFactory();
        validador = fabrica.getValidator();
    }

    @AfterAll
    static void cerrar() {
        fabrica.close();
    }

    @Test
    void aceptaSolicitudConModalidadVirtual() {
        var req = new SesionRequest(2L, 1L, FECHA, 60, Modalidad.VIRTUAL, "Repaso");

        assertTrue(validador.validate(req).isEmpty());
    }

    @Test
    void aceptaSolicitudConModalidadPresencial() {
        var req = new SesionRequest(2L, 1L, FECHA, 60, Modalidad.PRESENCIAL, null);

        assertTrue(validador.validate(req).isEmpty());
    }

    @Test
    void rechazaSolicitudSinModalidad() {
        var req = new SesionRequest(2L, 1L, FECHA, 60, null, "Repaso");

        Set<ConstraintViolation<SesionRequest>> errores = validador.validate(req);

        assertEquals(1, errores.size());
        assertEquals("modalidad", errores.iterator().next().getPropertyPath().toString());
    }

    @Test
    void elEnumSoloTieneVirtualYPresencial() {
        assertEquals(2, Modalidad.values().length);
        assertEquals(Modalidad.VIRTUAL, Modalidad.valueOf("VIRTUAL"));
        assertEquals(Modalidad.PRESENCIAL, Modalidad.valueOf("PRESENCIAL"));
    }
}

package cr.ac.ucr.edumentor.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import cr.ac.ucr.edumentor.dto.SesionRequest;
import cr.ac.ucr.edumentor.dto.SesionResponse;
import cr.ac.ucr.edumentor.exception.ConflictoNegocioException;
import cr.ac.ucr.edumentor.exception.ReglaNegocioException;
import cr.ac.ucr.edumentor.model.EstadoSesion;
import cr.ac.ucr.edumentor.model.Materia;
import cr.ac.ucr.edumentor.model.Modalidad;
import cr.ac.ucr.edumentor.model.Rol;
import cr.ac.ucr.edumentor.model.SesionTutoria;
import cr.ac.ucr.edumentor.model.Usuario;
import cr.ac.ucr.edumentor.repository.MateriaRepository;
import cr.ac.ucr.edumentor.repository.SesionTutoriaRepository;
import cr.ac.ucr.edumentor.repository.UsuarioRepository;

/**
 * Para no depender de la hora real se usa un reloj fijo:
 * "hoy" es el jueves 19/11/2026 a las 10:00 (hora de Costa Rica).
 */
@ExtendWith(MockitoExtension.class)
class SesionTutoriaServiceTest {

    private static final String EMAIL_ESTUDIANTE = "estudiante@ucr.ac.cr";
    private static final String EMAIL_TUTOR = "tutor@ucr.ac.cr";
    private static final ZoneId ZONA = ZoneId.of("America/Costa_Rica");
    private static final LocalDateTime AHORA = LocalDateTime.of(2026, 11, 19, 10, 0);

    // El lunes 23/11/2026 a las 08:00, la sesión que se intenta reservar en las
    // pruebas
    private static final LocalDateTime LUNES_8AM = LocalDateTime.of(2026, 11, 23, 8, 0);

    @Mock
    private SesionTutoriaRepository sesiones;

    @Mock
    private UsuarioRepository usuarios;

    @Mock
    private MateriaRepository materias;

    @Mock
    private DisponibilidadTutorService disponibilidades;

    private SesionTutoriaService servicio;

    private Usuario estudiante;
    private Usuario tutor;
    private Materia materia;

    @BeforeEach
    void preparar() {
        Clock relojFijo = Clock.fixed(AHORA.atZone(ZONA).toInstant(), ZONA);
        servicio = new SesionTutoriaService(sesiones, usuarios, materias, disponibilidades, relojFijo);

        estudiante = usuario(1L, EMAIL_ESTUDIANTE, "Ana", "Estudiante", Rol.ESTUDIANTE);
        tutor = usuario(2L, EMAIL_TUTOR, "Luis", "Tutor", Rol.TUTOR);

        materia = new Materia();
        materia.setId(1L);
        materia.setNombreMateria("Bases de Datos II");
    }


    @Test
    void solicitarRechazaSesionQueSeTraslapaConOtraDelTutor() {
       
        prepararSolicitudValida();
        when(disponibilidades.estaDisponible(2L, LocalDateTime.of(2026, 11, 23, 8, 30), 60))
                .thenReturn(true);
        when(sesiones.buscarDelTutorEnRango(eq(2L), any(), any(), any()))
                .thenReturn(List.of(sesion(10L, EstadoSesion.ACEPTADA, LUNES_8AM, 60)));

        var req = new SesionRequest(2L, 1L, LocalDateTime.of(2026, 11, 23, 8, 30), 60, Modalidad.PRESENCIAL, "Repaso");

        assertThrows(ConflictoNegocioException.class, () -> servicio.solicitar(EMAIL_ESTUDIANTE, req));
        verify(sesiones, never()).save(any());
    }

    @Test
    void solicitarGuardaSesionCuandoHayDisponibilidadYNoHayTraslape() {
        prepararSolicitudValida();
        when(disponibilidades.estaDisponible(2L, LUNES_8AM, 60)).thenReturn(true);
        when(sesiones.save(any())).thenAnswer(inv -> inv.getArgument(0));

        var req = new SesionRequest(2L, 1L, LUNES_8AM, 60, Modalidad.PRESENCIAL, "Repaso de JOINs");
        SesionResponse r = servicio.solicitar(EMAIL_ESTUDIANTE, req);

        assertEquals(EstadoSesion.SOLICITADA, r.estado());
        assertEquals(LUNES_8AM, r.fechaHora());
        assertEquals(LUNES_8AM.plusMinutes(60), r.fechaFin());
        verify(sesiones).save(any(SesionTutoria.class));
    }

    @Test
    void solicitarAceptaSesionQueEmpiezaJustoCuandoTerminaOtra() {
        prepararSolicitudValida();
        when(disponibilidades.estaDisponible(2L, LocalDateTime.of(2026, 11, 23, 9, 0), 60))
                .thenReturn(true);
        when(sesiones.buscarDelTutorEnRango(eq(2L), any(), any(), any()))
                .thenReturn(List.of(sesion(10L, EstadoSesion.ACEPTADA, LUNES_8AM, 60)));
        when(sesiones.save(any())).thenAnswer(inv -> inv.getArgument(0));

        var req = new SesionRequest(2L, 1L, LocalDateTime.of(2026, 11, 23, 9, 0), 60, Modalidad.PRESENCIAL, null);

        assertDoesNotThrow(() -> servicio.solicitar(EMAIL_ESTUDIANTE, req));
        verify(sesiones).save(any(SesionTutoria.class));
    }

    @Test
    void solicitarGuardaLaModalidadElegida() {
        prepararSolicitudValida();
        when(disponibilidades.estaDisponible(2L, LUNES_8AM, 60)).thenReturn(true);
        when(sesiones.save(any())).thenAnswer(inv -> inv.getArgument(0));

        var req = new SesionRequest(2L, 1L, LUNES_8AM, 60, Modalidad.VIRTUAL, "Repaso");
        SesionResponse r = servicio.solicitar(EMAIL_ESTUDIANTE, req);

        assertEquals(Modalidad.VIRTUAL, r.modalidad());
        ArgumentCaptor<SesionTutoria> guardada = ArgumentCaptor.forClass(SesionTutoria.class);
        verify(sesiones).save(guardada.capture());
        assertEquals(Modalidad.VIRTUAL, guardada.getValue().getModalidad());
    }

    @Test
    void solicitarGuardaModalidadPresencial() {
        prepararSolicitudValida();
        when(disponibilidades.estaDisponible(2L, LUNES_8AM, 60)).thenReturn(true);
        when(sesiones.save(any())).thenAnswer(inv -> inv.getArgument(0));

        var req = new SesionRequest(2L, 1L, LUNES_8AM, 60, Modalidad.PRESENCIAL, null);

        assertEquals(Modalidad.PRESENCIAL, servicio.solicitar(EMAIL_ESTUDIANTE, req).modalidad());
    }

    @Test
    void solicitarRechazaSiElTutorNoTieneDisponibilidad() {
        prepararSolicitudValida();
        when(disponibilidades.estaDisponible(2L, LUNES_8AM, 60)).thenReturn(false);

        var req = new SesionRequest(2L, 1L, LUNES_8AM, 60, Modalidad.PRESENCIAL, null);

        ReglaNegocioException ex = assertThrows(ReglaNegocioException.class,
                () -> servicio.solicitar(EMAIL_ESTUDIANTE, req));
        assertEquals(HttpStatus.UNPROCESSABLE_ENTITY, ex.getStatus());
        verify(sesiones, never()).save(any());
    }

    @Test
    void solicitarRechazaFechaEnElPasado() {
        when(usuarios.findByEmail(EMAIL_ESTUDIANTE)).thenReturn(Optional.of(estudiante));

        var req = new SesionRequest(2L, 1L, AHORA.minusDays(1), 60, Modalidad.PRESENCIAL, null);

        assertThrows(ReglaNegocioException.class, () -> servicio.solicitar(EMAIL_ESTUDIANTE, req));
        verify(sesiones, never()).save(any());
    }

    @Test
    void cancelarRechazaSiFaltanMenosDeDosHoras() {
       
        SesionTutoria s = sesion(5L, EstadoSesion.ACEPTADA, AHORA.plusMinutes(90), 60);
        when(sesiones.findById(5L)).thenReturn(Optional.of(s));

        ReglaNegocioException ex = assertThrows(ReglaNegocioException.class,
                () -> servicio.cancelar(EMAIL_ESTUDIANTE, 5L));
        assertEquals(HttpStatus.UNPROCESSABLE_ENTITY, ex.getStatus());
        assertEquals(EstadoSesion.ACEPTADA, s.getEstado());
        verify(sesiones, never()).save(any());
    }

    @Test
    void cancelarPermiteSiFaltanExactamenteDosHoras() {
        SesionTutoria s = sesion(5L, EstadoSesion.ACEPTADA, AHORA.plusHours(2), 60);
        when(sesiones.findById(5L)).thenReturn(Optional.of(s));

        SesionResponse r = servicio.cancelar(EMAIL_ESTUDIANTE, 5L);

        assertEquals(EstadoSesion.CANCELADA, r.estado());
        verify(sesiones).save(s);
    }

    @Test
    void cancelarRechazaAUnUsuarioQueNoParticipaEnLaSesion() {
        SesionTutoria s = sesion(5L, EstadoSesion.ACEPTADA, AHORA.plusDays(2), 60);
        when(sesiones.findById(5L)).thenReturn(Optional.of(s));

        ReglaNegocioException ex = assertThrows(ReglaNegocioException.class,
                () -> servicio.cancelar("otro@ucr.ac.cr", 5L));
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatus());
        verify(sesiones, never()).save(any());
    }

    @Test
    void tutorPuedeAceptarUnaSolicitud() {
        SesionTutoria s = sesion(5L, EstadoSesion.SOLICITADA, AHORA.plusDays(2), 60);
        when(sesiones.findById(5L)).thenReturn(Optional.of(s));

        SesionResponse r = servicio.aceptar(EMAIL_TUTOR, 5L);

        assertEquals(EstadoSesion.ACEPTADA, r.estado());
    }

    @Test
    void noSePuedeConcluirUnaSesionQueNoHaIniciado() {
        SesionTutoria s = sesion(5L, EstadoSesion.SOLICITADA, AHORA.plusDays(2), 60);
        when(sesiones.findById(5L)).thenReturn(Optional.of(s));

        assertThrows(ConflictoNegocioException.class, () -> servicio.concluir(EMAIL_TUTOR, 5L));
        assertEquals(EstadoSesion.SOLICITADA, s.getEstado());
        verify(sesiones, never()).save(any());
    }

    @Test
    void otroTutorNoPuedeAceptarSesionAjena() {
        SesionTutoria s = sesion(5L, EstadoSesion.SOLICITADA, AHORA.plusDays(2), 60);
        when(sesiones.findById(5L)).thenReturn(Optional.of(s));

        ReglaNegocioException ex = assertThrows(ReglaNegocioException.class,
                () -> servicio.aceptar("otrotutor@ucr.ac.cr", 5L));
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatus());
    }

    @Test
    void maquinaDeEstadosSoloPermiteLasTransicionesDefinidas() {
        assertTrue(EstadoSesion.SOLICITADA.puedePasarA(EstadoSesion.ACEPTADA));
        assertTrue(EstadoSesion.ACEPTADA.puedePasarA(EstadoSesion.EN_CURSO));
        assertTrue(EstadoSesion.EN_CURSO.puedePasarA(EstadoSesion.CONCLUIDA));
        assertFalse(EstadoSesion.EN_CURSO.puedePasarA(EstadoSesion.CANCELADA));
        assertFalse(EstadoSesion.CONCLUIDA.puedePasarA(EstadoSesion.ACEPTADA));
        assertFalse(EstadoSesion.RECHAZADA.puedePasarA(EstadoSesion.ACEPTADA));
        assertFalse(EstadoSesion.CANCELADA.puedePasarA(EstadoSesion.SOLICITADA));
    }

   
    private void prepararSolicitudValida() {
        when(usuarios.findByEmail(EMAIL_ESTUDIANTE)).thenReturn(Optional.of(estudiante));
        when(usuarios.findById(2L)).thenReturn(Optional.of(tutor));
        when(materias.findById(1L)).thenReturn(Optional.of(materia));
    }

    private Usuario usuario(Long id, String email, String nombre, String apellido, Rol rol) {
        Usuario u = new Usuario();
        u.setId(id);
        u.setEmail(email);
        u.setNombre(nombre);
        u.setApellido(apellido);
        u.setRol(rol);
        return u;
    }

    private SesionTutoria sesion(Long id, EstadoSesion estado, LocalDateTime fechaHora, int duracion) {
        SesionTutoria s = new SesionTutoria();
        s.setId(id);
        s.setEstudiante(estudiante);
        s.setTutor(tutor);
        s.setMateria(materia);
        s.setFechaHora(fechaHora);
        s.setDuracionMinutos(duracion);
        s.setEstado(estado);
        return s;
    }
}

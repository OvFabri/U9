package mx.edu.backendacademico.repository;

import static org.junit.jupiter.api.Assertions.*;
import java.time.LocalDateTime;
import mx.edu.backendacademico.domain.*;
import mx.edu.backendacademico.exception.OperacionAcademicaException;
import mx.edu.backendacademico.repository.jpa.*;
import mx.edu.backendacademico.service.InscripcionService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest
@Testcontainers
class PostgresIntegrationTest {
    @Container
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        // Un puerto efímero impide depender de una base compartida de tu equipo.
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
    }

    @Autowired AlumnoSpringDataRepository alumnos;
    @Autowired MateriaRepository materias;
    @Autowired InscripcionRepository inscripciones;
    @Autowired InscripcionService servicio;

    @Test void noSobrepasaElCupoNiRepiteUnaInscripcion() {
        var a = alumnos.saveAndFlush(new AlumnoEntity(new Alumno(null, "P1", "Ada", "ada@u.mx", EstatusAlumno.ACTIVO)));
        var b = alumnos.saveAndFlush(new AlumnoEntity(new Alumno(null, "P2", "Emmy", "emmy@u.mx", EstatusAlumno.ACTIVO)));
        var materia = materias.saveAndFlush(new MateriaEntity("P101", "Pruebas", 4, 1));
        servicio.inscribir(a.getId(), materia.getId());
        var repetida = assertThrows(OperacionAcademicaException.class, () -> servicio.inscribir(a.getId(), materia.getId()));
        assertEquals("INSCRIPCION_DUPLICADA", repetida.getCodigo());
        var llena = assertThrows(OperacionAcademicaException.class, () -> servicio.inscribir(b.getId(), materia.getId()));
        assertEquals("SIN_CUPO", llena.getCodigo());
        // Las llamadas anteriores pasaron por el proxy real y terminaron su transacción.
        assertEquals(1, inscripciones.countByMateriaId(materia.getId()));
    }

    @Test void postgresRechazaLaMismaInscripcionPorRestriccionUnique() {
        String sufijo = Long.toString(System.nanoTime());
        String corto = sufijo.substring(sufijo.length() - 8);
        var alumno = alumnos.saveAndFlush(new AlumnoEntity(
            new Alumno(null, "U" + corto, "Ada", "ada" + corto + "@u.mx", EstatusAlumno.ACTIVO)));
        var materia = materias.saveAndFlush(new MateriaEntity("U" + corto, "Unicidad", 4, 10));
        servicio.inscribir(alumno.getId(), materia.getId());

        var alumnoPersistido = alumnos.findById(alumno.getId()).orElseThrow();
        var materiaPersistida = materias.findById(materia.getId()).orElseThrow();
        var violacion = assertThrows(org.springframework.dao.DataIntegrityViolationException.class,
            () -> inscripciones.saveAndFlush(
                new InscripcionEntity(alumnoPersistido, materiaPersistida, LocalDateTime.now())));

        assertTrue(violacion.getMostSpecificCause().getMessage().contains("uk_inscripcion"),
            "La falla debe venir de la restricción UNIQUE de PostgreSQL, no de la regla del servicio");
        assertEquals(1, inscripciones.countByMateriaId(materia.getId()));
    }
}

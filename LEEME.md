# Unidad 09 — Arquitectura y evidencia mediante pruebas

## Contenido

- `codigo/U09-inicio`: proyecto completo a partir del ZIP de inicio, con las tres capas de pruebas del dashboard y los dos casos del reto.
- `evidencia/pruebas-completas.txt`: suite final en el proyecto restaurado. Resultado: 11 pruebas, 0 fallidas, 0 errores y 0 omitidas.
- `evidencia/mutacion-http-sin-location.txt`: prueba del reto falla cuando se quita temporalmente la cabecera `Location`; la aserción detecta que falta `/api/v1/alumnos/7`.
- `evidencia/mutacion-postgres-sin-unique.txt`: prueba del reto falla cuando se quita temporalmente `UNIQUE` de la migración; PostgreSQL acepta el duplicado y la prueba detecta que no se lanza la violación esperada.

Los dos defectos temporales fueron revertidos. La suite completa pasó después de restaurar el controlador y la migración.

## Por qué las pruebas cubren fallas distintas

La prueba MVC usa `MockMvc` y un servicio simulado. Comprueba el contrato HTTP: status 201, cabecera `Location` con el ID correcto y respuesta JSON. No abre puerto TCP ni prueba la base de datos.

La prueba de integración usa Testcontainers con PostgreSQL 17, aplica las migraciones con Flyway e intenta persistir directamente una segunda fila con la misma pareja de alumno y materia. Comprueba la restricción `UNIQUE` física de la base de datos; no depende de la validación del servicio. La prueba secuencial adicional también verifica admisión, duplicado de negocio y cupo mediante el bean real de Spring.

La prueba unitaria de servicio usa un mock de repositorio para comprobar reglas y efectos observables sin infraestructura. Cada nivel enfoca un contrato diferente.

## Repetir las pruebas

El proyecto usa Java 21 y Spring Boot 4.1.0. Para las pruebas MVC y de servicio:

```bash
./mvnw -B -Dtest=AlumnoServiceTest,AlumnoControllerTest test
```

La integración necesita Docker o una API compatible con Docker iniciada y la imagen `postgres:17-alpine` accesible. Después:

```bash
./mvnw -B -Dtest=PostgresIntegrationTest test
./mvnw -B test
```

En esta computadora la integración se ejecutó a través de la API compatible de Podman. Testcontainers eligió un puerto efímero y eliminó su base temporal al terminar.

## Entrega en Teams

Sube `U09-entrega.zip` a la tarea de la Unidad 09. Incluye el código y las evidencias de ejecución, incluidas las dos pruebas de mutación intencional que se restauraron después.

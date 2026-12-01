# AGENTS.md

## Proyecto

- API REST con Spring Boot para gestionar incidencias del centro educativo con autenticación JWT.
- Java 21, Maven, Spring MVC, Spring Data JPA, Spring Security, MySQL (y H2 en tests).
- Paquete base: `es.iesjuanbosco.incidenciascentro`.

## Estructura

- `controller/`: endpoints REST (`AuthController`, `IncidenciaController`, `UsuarioController`).
- `service/`: lógica de negocio (`AuthService`, `IncidenciaService`, `UsuarioService`).
- `security/`: configuración de seguridad y JWT (`SecurityConfig`, `JwtService`, `JwtAuthFilter`, `CustomUserDetailsService`).
- `entity/`: entidades JPA y enums (`Usuario`, `Incidencia`, `Rol`, `EstadoIncidencia`).
- `dto/`: objetos de entrada (`*Request`) y salida (`*Response`).
- `repository/`: interfaces `JpaRepository` (`UsuarioRepository`, `IncidenciaRepository`).
- `exception/`: excepciones propias y `GlobalExceptionHandler`.
- `frontend/`: cliente web con HTML, CSS y JavaScript puro (sin frameworks).

## Convenciones y restricciones de clase

- Usa solo tecnologías vistas en clase: Spring Boot, Spring Security con JWT (`jjwt`), Spring Data JPA, Lombok, Validation y HTML/JS vanilla.
- Inyección de dependencias siempre por constructor (sin `@Autowired` en campos).
- Los controladores no acceden a repositorios directamente; toda la lógica va en los servicios.
- Usa DTOs para no exponer entidades ni contraseñas en las respuestas.
- El registro público (`/auth/register`) asigna siempre `ROLE_USER` y cifra la contraseña con `BCryptPasswordEncoder`.
- Al crear una incidencia, el autor se obtiene del usuario autenticado (`Authentication`), nunca del cuerpo de la petición.
- Un usuario con `ROLE_USER` solo puede consultar sus propias incidencias tanto en el listado como en `GET /incidencias/{id}`.

## Validación

- Ejecuta los tests con `.\mvnw.cmd test` (o `./mvnw test` en Linux/macOS).

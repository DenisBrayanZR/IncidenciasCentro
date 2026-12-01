# Incidencias del Centro (API REST con JWT)

Aplicación web para registrar y gestionar incidencias de un centro educativo (averías en aulas, fallos en equipos informáticos, etc.) usando Spring Boot, Spring Security, JWT y un frontend básico en HTML y JavaScript.

## Funcionalidades

- **Registro y login con JWT**: registro público con rol inicial `ROLE_USER` y contraseña cifrada con BCrypt; login que devuelve un JWT firmado con clave configurada en propiedades.
- **Gestión de incidencias**: cada incidencia tiene título, descripción, fecha de creación, estado (`ABIERTA`, `EN_PROCESO`, `RESUELTA`) y autor (obtenido automáticamente del usuario autenticado).
- **Control de acceso por rol y propiedad**:
  - `ROLE_USER`: crea incidencias y solo puede consultar las suyas (ni en el listado ni por URL `/incidencias/{id}` puede ver las de otros).
  - `ROLE_TECNICO`: consulta cualquier incidencia y cambia su estado.
  - `ROLE_ADMIN`: tiene acceso completo, puede eliminar incidencias, listar usuarios y cambiar sus roles.

## Requisitos y configuración

- Java 21
- Maven Wrapper incluido (`mvnw.cmd` / `./mvnw`)
- Python 3 (opcional, para servir el frontend y ejecutar `comprobar_api.py`)

### 1. Base de datos y propiedades

El proyecto viene configurado con **H2 en modo archivo** (`./data/incidencias`) para poder ejecutarlo directamente sin instalar MySQL ni Docker, manteniendo los datos guardados al reiniciar la aplicación.

Si en algún momento quieres usar MySQL, solo tienes que descomentar las propiedades de MySQL en `src/main/resources/application.properties`.

### 2. Ejecutar el backend

```bash
.\mvnw.cmd spring-boot:run
```

La API quedará disponible en `http://localhost:8080`.

Para ejecutar los tests automatizados:

```bash
.\mvnw.cmd test
```

### 3. Crear el primer administrador

Registra un usuario (por ejemplo `admin@centro.es`) desde el frontend o con Postman (`POST /auth/register`), abre la consola de H2 en `http://localhost:8080/h2-console` (JDBC URL: `jdbc:h2:file:./data/incidencias;MODE=MySQL;DB_CLOSE_ON_EXIT=FALSE`, usuario `sa`, sin contraseña) y ejecuta:

```sql
UPDATE usuarios SET rol = 'ROLE_ADMIN' WHERE email = 'admin@centro.es';
```

Después inicia sesión con ese usuario y usa el panel de administración para asignar el rol `ROLE_TECNICO` a otro usuario.

### 4. Ejecutar el frontend y comprobar la API con Python

Puedes abrir `frontend/index.html` directamente o servirlo con Python desde `frontend/`:

```bash
python -m http.server 5500
```

Con el backend arrancado, también puedes ejecutar el script de comprobaciones:

```bash
python comprobar_api.py
```

## Endpoints principales

| Método | Ruta | Permisos | Descripción |
| :--- | :--- | :--- | :--- |
| `POST` | `/auth/register` | Público | Registra un usuario con `ROLE_USER` |
| `POST` | `/auth/login` | Público | Autentica y devuelve el JWT |
| `GET` | `/incidencias` | Autenticado | Lista incidencias (`USER` solo las suyas; `TECNICO`/`ADMIN` todas) |
| `GET` | `/incidencias/{id}` | Autenticado | Obtiene una incidencia (`USER` solo si es suya; si no, `403`) |
| `POST` | `/incidencias` | Autenticado | Crea una incidencia asignando el autor desde el token |
| `PATCH` | `/incidencias/{id}/estado` | `TECNICO`, `ADMIN` | Cambia el estado (`ABIERTA`, `EN_PROCESO`, `RESUELTA`) |
| `DELETE` | `/incidencias/{id}` | `ADMIN` | Elimina una incidencia (`204 No Content`) |
| `GET` | `/usuarios` | `ADMIN` | Lista todos los usuarios |
| `PATCH` | `/usuarios/{id}/rol` | `ADMIN` | Cambia el rol de un usuario |

## Uso de Inteligencia Artificial

- **Herramienta utilizada**: Gemini (chat web).
- **Cómo se utilizó**: se usó como apoyo para generar código repetitivo y aburrido que no aporta lógica compleja, como por ejemplo:
  - Los DTOs (`RegisterRequest`, `LoginRequest`, `IncidenciaRequest`, `IncidenciaResponse`, `UsuarioResponse`, etc.) con sus anotaciones de Lombok y `@NotBlank` / `@Email` / `@Size`.
  - La estructura HTML base de las tablas y formularios del frontend junto con el CSS básico.
  - La configuración inicial de los tests de integración con `MockMvc`.
- La lógica de seguridad (`SecurityConfig`, `JwtService`, `JwtAuthFilter`), el control de propiedad en `IncidenciaService` y el manejo de excepciones se revisaron y adaptaron manualmente según lo visto en clase.

### Prompts reales utilizados

1. *"Tengo estas entidades Usuario e Incidencia en Spring Boot con Lombok. Genérame los DTOs Request y Response con validaciones jakarta.validation para registro, login, crear incidencia, cambiar estado y cambiar rol."*
2. *"Hazme un HTML sencillo con un CSS limpio para probar una API REST con login, registro, una tabla de incidencias con selector de estado y botón de borrar, y una tabla de usuarios."*
3. *"Dame ejemplos de peticiones MockMvc para probar que un usuario con ROLE_USER recibe 403 al consultar una incidencia que no es suya y 401 sin token."*

## Problemas encontrados y decisiones técnicas

- **Respuestas 401 vs 403 personalizadas**: por defecto Spring Security devolvía respuestas vacías en algunos errores de filtro. Se configuraron `authenticationEntryPoint` (401) y `accessDeniedHandler` (403) en `SecurityConfig` junto con `GlobalExceptionHandler` para devolver siempre JSON con el campo `error`.
- **Autor en `POST /incidencias`**: se ignoró cualquier campo de autor en `IncidenciaRequest` y se obtiene directamente desde `Authentication.getName()` en `IncidenciaService`.
- **Token inválido en `JwtAuthFilter`**: si el token viene manipulado o caducado, `jjwt` lanza `JwtException`. Se captura en el filtro para limpiar el `SecurityContextHolder` y dejar que el `AuthenticationEntryPoint` responda con `401`.

## Para pensar: cambio de rol con un JWT válido

### ¿Qué pasa si un administrador cambia el rol de un usuario mientras este conserva un JWT válido?

En esta API, `JwtAuthFilter` lee los roles directamente de los claims del JWT (`roles`) sin consultar la base de datos en cada petición. Por tanto, mientras el token no caduque, **el usuario seguirá conservando los permisos antiguos que lleva firmados dentro de su JWT** hasta que vuelva a iniciar sesión y obtenga un token nuevo.

### Comparativa de posibles soluciones

1. **Consultar la base de datos en `JwtAuthFilter` (via `UserDetailsService`)**:
   - *Ventaja*: el cambio de rol es inmediato en la siguiente petición y es muy fácil de implementar.
   - *Inconveniente*: añade una consulta `SELECT` a la base de datos en cada petición HTTP, perdiendo parte de la ventaja de rendimiento de los JWT sin estado (*stateless*).
2. **Versión de token (`tokenVersion`) en usuario / caché en Redis**:
   - *Ventaja*: al cambiar el rol se incrementa un contador en BD o se invalida en Redis; si no coincide con el claim del JWT, se rechaza con 401.
   - *Inconveniente*: requiere mantener estado en servidor (BD o Redis) y obliga al cliente a refrescar el token.
3. **Access Token corto (5-15 min) + Refresh Token**:
   - *Ventaja*: mantiene el filtro 100% *stateless* para el Access Token y limita el margen de desfase a unos pocos minutos; al renovar con el Refresh Token se consultan los roles actualizados en BD.
   - *Inconveniente*: mayor complejidad en backend y frontend para renovar tokens automáticamente.

**Propuesta**: para una aplicación pequeña de centro educativo, la opción más equilibrada es **consultar el rol actualizado en `JwtAuthFilter`** (o usar **Access Token corto + Refresh Token** si el tráfico creciera mucho).

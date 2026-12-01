package es.iesjuanbosco.incidenciascentro;

import es.iesjuanbosco.incidenciascentro.entity.Rol;
import es.iesjuanbosco.incidenciascentro.entity.Usuario;
import es.iesjuanbosco.incidenciascentro.repository.IncidenciaRepository;
import es.iesjuanbosco.incidenciascentro.repository.UsuarioRepository;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.Date;
import java.util.List;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class IncidenciasCentroIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private IncidenciaRepository incidenciaRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Value("${jwt.secret}")
    private String secretKey;

    private String tokenAna;
    private String tokenLuis;
    private String tokenTecnico;
    private String tokenAdmin;
    private Long idLuis;

    @BeforeEach
    void setUp() throws Exception {
        incidenciaRepository.deleteAll();
        usuarioRepository.deleteAll();

        // Creamos admin inicial directamente en BD
        usuarioRepository.save(Usuario.builder()
                .nombre("Admin")
                .email("admin@centro.es")
                .password(passwordEncoder.encode("admin123"))
                .rol(Rol.ROLE_ADMIN)
                .build());

        // Creamos dos usuarios básicos por registro público y un técnico
        registrar("Ana", "ana@centro.es", "123456");
        Usuario luis = usuarioRepository.save(Usuario.builder()
                .nombre("Luis")
                .email("luis@centro.es")
                .password(passwordEncoder.encode("123456"))
                .rol(Rol.ROLE_USER)
                .build());
        idLuis = luis.getId();

        usuarioRepository.save(Usuario.builder()
                .nombre("Tecnico")
                .email("tecnico@centro.es")
                .password(passwordEncoder.encode("123456"))
                .rol(Rol.ROLE_TECNICO)
                .build());

        tokenAna = login("ana@centro.es", "123456");
        tokenLuis = login("luis@centro.es", "123456");
        tokenTecnico = login("tecnico@centro.es", "123456");
        tokenAdmin = login("admin@centro.es", "admin123");
    }

    @Test
    void sinTokenDevuelve401() throws Exception {
        mockMvc.perform(get("/incidencias"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void tokenInvalidoOCaducadoDevuelve401() throws Exception {
        mockMvc.perform(get("/incidencias")
                        .header("Authorization", "Bearer token.invalido.aqui"))
                .andExpect(status().isUnauthorized());

        String tokenCaducado = Jwts.builder()
                .subject("ana@centro.es")
                .claim("roles", List.of("ROLE_USER"))
                .issuedAt(new Date(System.currentTimeMillis() - 10000))
                .expiration(new Date(System.currentTimeMillis() - 5000))
                .signWith(Keys.hmacShaKeyFor(Decoders.BASE64.decode(secretKey)))
                .compact();

        mockMvc.perform(get("/incidencias")
                        .header("Authorization", "Bearer " + tokenCaducado))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void userSoloVeYSoloAccedeASusPropiasIncidencias() throws Exception {
        Long idIncidenciaAna = crearIncidencia(tokenAna, "Proyector roto", "Aula 101 sin señal");
        Long idIncidenciaLuis = crearIncidencia(tokenLuis, "PC no enciende", "Aula 204 puesto 3");

        // Ana solo ve su incidencia en el listado
        mockMvc.perform(get("/incidencias")
                        .header("Authorization", "Bearer " + tokenAna))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(idIncidenciaAna))
                .andExpect(jsonPath("$[0].autorEmail").value("ana@centro.es"));

        // Ana puede ver la suya por ID
        mockMvc.perform(get("/incidencias/" + idIncidenciaAna)
                        .header("Authorization", "Bearer " + tokenAna))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.titulo").value("Proyector roto"));

        // Ana NO puede ver la de Luis cambiando el ID en la URL -> 403
        mockMvc.perform(get("/incidencias/" + idIncidenciaLuis)
                        .header("Authorization", "Bearer " + tokenAna))
                .andExpect(status().isForbidden());
    }

    @Test
    void tecnicoPuedeVerTodasYCambiarEstadoPeroNoBorrar() throws Exception {
        Long idIncidenciaAna = crearIncidencia(tokenAna, "Sin internet", "Fallo en el switch");

        mockMvc.perform(get("/incidencias")
                        .header("Authorization", "Bearer " + tokenTecnico))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));

        // USER no puede cambiar estado -> 403
        mockMvc.perform(patch("/incidencias/" + idIncidenciaAna + "/estado")
                        .header("Authorization", "Bearer " + tokenAna)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"estado\":\"EN_PROCESO\"}"))
                .andExpect(status().isForbidden());

        // TECNICO sí puede cambiar estado -> 200
        mockMvc.perform(patch("/incidencias/" + idIncidenciaAna + "/estado")
                        .header("Authorization", "Bearer " + tokenTecnico)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"estado\":\"EN_PROCESO\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("EN_PROCESO"));

        // TECNICO no puede eliminar -> 403
        mockMvc.perform(delete("/incidencias/" + idIncidenciaAna)
                        .header("Authorization", "Bearer " + tokenTecnico))
                .andExpect(status().isForbidden());
    }

    @Test
    void soloAdminPuedeEliminarYGestionarRoles() throws Exception {
        Long idIncidencia = crearIncidencia(tokenAna, "Persiana rota", "Aula 102");

        // USER y TECNICO no pueden consultar usuarios -> 403
        mockMvc.perform(get("/usuarios")
                        .header("Authorization", "Bearer " + tokenAna))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/usuarios")
                        .header("Authorization", "Bearer " + tokenTecnico))
                .andExpect(status().isForbidden());

        // ADMIN consulta usuarios y cambia el rol de Luis a ROLE_TECNICO
        mockMvc.perform(get("/usuarios")
                        .header("Authorization", "Bearer " + tokenAdmin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(4)));

        mockMvc.perform(patch("/usuarios/" + idLuis + "/rol")
                        .header("Authorization", "Bearer " + tokenAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rol\":\"ROLE_TECNICO\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rol").value("ROLE_TECNICO"));

        // Rol inválido -> 400
        mockMvc.perform(patch("/usuarios/" + idLuis + "/rol")
                        .header("Authorization", "Bearer " + tokenAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rol\":\"ROLE_SUPERADMIN\"}"))
                .andExpect(status().isBadRequest());

        // ADMIN elimina incidencia -> 204
        mockMvc.perform(delete("/incidencias/" + idIncidencia)
                        .header("Authorization", "Bearer " + tokenAdmin))
                .andExpect(status().isNoContent());
    }

    private void registrar(String nombre, String email, String password) throws Exception {
        String body = String.format("{\"nombre\":\"%s\",\"email\":\"%s\",\"password\":\"%s\"}",
                nombre, email, password);
        mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.rol").value("ROLE_USER"));
    }

    private String login(String email, String password) throws Exception {
        String body = String.format("{\"email\":\"%s\",\"password\":\"%s\"}", email, password);
        MvcResult result = mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        return json.get("token").asText();
    }

    private Long crearIncidencia(String token, String titulo, String descripcion) throws Exception {
        String body = String.format("{\"titulo\":\"%s\",\"descripcion\":\"%s\"}", titulo, descripcion);
        MvcResult result = mockMvc.perform(post("/incidencias")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.estado").value("ABIERTA"))
                .andReturn();
        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        return json.get("id").asLong();
    }
}

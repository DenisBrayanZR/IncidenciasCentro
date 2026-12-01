package es.iesjuanbosco.incidenciascentro.service;

import es.iesjuanbosco.incidenciascentro.dto.IncidenciaRequest;
import es.iesjuanbosco.incidenciascentro.dto.IncidenciaResponse;
import es.iesjuanbosco.incidenciascentro.entity.EstadoIncidencia;
import es.iesjuanbosco.incidenciascentro.entity.Incidencia;
import es.iesjuanbosco.incidenciascentro.entity.Rol;
import es.iesjuanbosco.incidenciascentro.entity.Usuario;
import es.iesjuanbosco.incidenciascentro.exception.RecursoNoEncontradoException;
import es.iesjuanbosco.incidenciascentro.repository.IncidenciaRepository;
import es.iesjuanbosco.incidenciascentro.repository.UsuarioRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional
public class IncidenciaService {

    private final IncidenciaRepository incidenciaRepository;
    private final UsuarioRepository usuarioRepository;

    public IncidenciaService(IncidenciaRepository incidenciaRepository,
                             UsuarioRepository usuarioRepository) {
        this.incidenciaRepository = incidenciaRepository;
        this.usuarioRepository = usuarioRepository;
    }

    @Transactional(readOnly = true)
    public List<IncidenciaResponse> listar(Authentication authentication) {
        Usuario usuario = obtenerUsuarioAutenticado(authentication);

        // Si es USER solo ve sus propias incidencias; TECNICO y ADMIN ven todas
        List<Incidencia> incidencias = usuario.getRol() == Rol.ROLE_USER
                ? incidenciaRepository.findByAutorId(usuario.getId())
                : incidenciaRepository.findAll();

        return incidencias.stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public IncidenciaResponse obtenerPorId(Long id, Authentication authentication) {
        Usuario usuario = obtenerUsuarioAutenticado(authentication);
        Incidencia incidencia = incidenciaRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Incidencia no encontrada con id: " + id));

        // Un USER no puede consultar una incidencia ajena aunque conozca su id en la URL
        if (usuario.getRol() == Rol.ROLE_USER && !incidencia.getAutor().getId().equals(usuario.getId())) {
            throw new AccessDeniedException("No tienes permiso para consultar incidencias de otros usuarios");
        }

        return toResponse(incidencia);
    }

    public IncidenciaResponse crear(IncidenciaRequest request, Authentication authentication) {
        // El autor se obtiene siempre de la identidad autenticada, nunca del JSON del cliente
        Usuario autor = obtenerUsuarioAutenticado(authentication);

        Incidencia incidencia = Incidencia.builder()
                .titulo(request.getTitulo())
                .descripcion(request.getDescripcion())
                .estado(EstadoIncidencia.ABIERTA)
                .autor(autor)
                .build();

        incidenciaRepository.saveAndFlush(incidencia);
        return toResponse(incidencia);
    }

    public IncidenciaResponse cambiarEstado(Long id, String nuevoEstado) {
        Incidencia incidencia = incidenciaRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Incidencia no encontrada con id: " + id));

        EstadoIncidencia estado;
        try {
            estado = EstadoIncidencia.valueOf(nuevoEstado.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("Estado no válido. Valores permitidos: ABIERTA, EN_PROCESO, RESUELTA");
        }

        incidencia.setEstado(estado);
        incidenciaRepository.saveAndFlush(incidencia);
        return toResponse(incidencia);
    }

    public void eliminar(Long id) {
        Incidencia incidencia = incidenciaRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Incidencia no encontrada con id: " + id));
        incidenciaRepository.delete(incidencia);
    }

    private Usuario obtenerUsuarioAutenticado(Authentication authentication) {
        String email = authentication.getName();
        return usuarioRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new RecursoNoEncontradoException("Usuario autenticado no encontrado"));
    }

    private IncidenciaResponse toResponse(Incidencia incidencia) {
        return IncidenciaResponse.builder()
                .id(incidencia.getId())
                .titulo(incidencia.getTitulo())
                .descripcion(incidencia.getDescripcion())
                .fechaCreacion(incidencia.getFechaCreacion())
                .estado(incidencia.getEstado())
                .autorId(incidencia.getAutor().getId())
                .autorNombre(incidencia.getAutor().getNombre())
                .autorEmail(incidencia.getAutor().getEmail())
                .build();
    }
}

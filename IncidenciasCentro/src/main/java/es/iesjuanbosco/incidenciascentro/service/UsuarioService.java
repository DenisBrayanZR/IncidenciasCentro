package es.iesjuanbosco.incidenciascentro.service;

import es.iesjuanbosco.incidenciascentro.dto.UsuarioResponse;
import es.iesjuanbosco.incidenciascentro.entity.Rol;
import es.iesjuanbosco.incidenciascentro.entity.Usuario;
import es.iesjuanbosco.incidenciascentro.exception.RecursoNoEncontradoException;
import es.iesjuanbosco.incidenciascentro.repository.UsuarioRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional
public class UsuarioService {

    private final UsuarioRepository usuarioRepository;

    public UsuarioService(UsuarioRepository usuarioRepository) {
        this.usuarioRepository = usuarioRepository;
    }

    @Transactional(readOnly = true)
    public List<UsuarioResponse> listarTodos() {
        return usuarioRepository.findAll().stream()
                .map(this::toResponse)
                .toList();
    }

    public UsuarioResponse cambiarRol(Long id, String nuevoRol) {
        Usuario usuario = usuarioRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Usuario no encontrado con id: " + id));

        Rol rol;
        try {
            rol = Rol.valueOf(nuevoRol.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("Rol no válido. Valores permitidos: ROLE_USER, ROLE_TECNICO, ROLE_ADMIN");
        }

        usuario.setRol(rol);
        usuarioRepository.saveAndFlush(usuario);
        return toResponse(usuario);
    }

    private UsuarioResponse toResponse(Usuario usuario) {
        return UsuarioResponse.builder()
                .id(usuario.getId())
                .nombre(usuario.getNombre())
                .email(usuario.getEmail())
                .rol(usuario.getRol())
                .fechaRegistro(usuario.getFechaRegistro())
                .build();
    }
}

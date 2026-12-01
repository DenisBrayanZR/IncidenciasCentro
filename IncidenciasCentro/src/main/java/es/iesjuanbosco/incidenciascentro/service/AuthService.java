package es.iesjuanbosco.incidenciascentro.service;

import es.iesjuanbosco.incidenciascentro.dto.AuthResponse;
import es.iesjuanbosco.incidenciascentro.dto.LoginRequest;
import es.iesjuanbosco.incidenciascentro.dto.RegisterRequest;
import es.iesjuanbosco.incidenciascentro.dto.UsuarioResponse;
import es.iesjuanbosco.incidenciascentro.entity.Rol;
import es.iesjuanbosco.incidenciascentro.entity.Usuario;
import es.iesjuanbosco.incidenciascentro.exception.EmailRepetidoException;
import es.iesjuanbosco.incidenciascentro.repository.UsuarioRepository;
import es.iesjuanbosco.incidenciascentro.security.JwtService;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class AuthService {

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;

    public AuthService(UsuarioRepository usuarioRepository,
                       PasswordEncoder passwordEncoder,
                       AuthenticationManager authenticationManager,
                       JwtService jwtService) {
        this.usuarioRepository = usuarioRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
    }

    public UsuarioResponse register(RegisterRequest request) {
        if (usuarioRepository.findByEmailIgnoreCase(request.getEmail()).isPresent()) {
            throw new EmailRepetidoException();
        }

        // El registro público siempre asigna ROLE_USER, nunca roles privilegiados
        Usuario usuario = Usuario.builder()
                .nombre(request.getNombre())
                .email(request.getEmail().toLowerCase())
                .password(passwordEncoder.encode(request.getPassword()))
                .rol(Rol.ROLE_USER)
                .build();

        usuarioRepository.saveAndFlush(usuario);

        return UsuarioResponse.builder()
                .id(usuario.getId())
                .nombre(usuario.getNombre())
                .email(usuario.getEmail())
                .rol(usuario.getRol())
                .fechaRegistro(usuario.getFechaRegistro())
                .build();
    }

    public AuthResponse login(LoginRequest request) {
        authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.getEmail(), request.getPassword())
        );

        Usuario usuario = usuarioRepository.findByEmailIgnoreCase(request.getEmail())
                .orElseThrow();

        String token = jwtService.generarToken(usuario);

        return AuthResponse.builder()
                .token(token)
                .id(usuario.getId())
                .email(usuario.getEmail())
                .nombre(usuario.getNombre())
                .rol(usuario.getRol().name())
                .build();
    }
}

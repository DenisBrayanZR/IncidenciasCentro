package es.iesjuanbosco.incidenciascentro.controller;

import es.iesjuanbosco.incidenciascentro.dto.CambioEstadoRequest;
import es.iesjuanbosco.incidenciascentro.dto.IncidenciaRequest;
import es.iesjuanbosco.incidenciascentro.dto.IncidenciaResponse;
import es.iesjuanbosco.incidenciascentro.service.IncidenciaService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/incidencias")
public class IncidenciaController {

    private final IncidenciaService incidenciaService;

    public IncidenciaController(IncidenciaService incidenciaService) {
        this.incidenciaService = incidenciaService;
    }

    @GetMapping
    public ResponseEntity<List<IncidenciaResponse>> listar(Authentication authentication) {
        return ResponseEntity.ok(incidenciaService.listar(authentication));
    }

    @GetMapping("/{id}")
    public ResponseEntity<IncidenciaResponse> obtenerPorId(@PathVariable Long id, Authentication authentication) {
        return ResponseEntity.ok(incidenciaService.obtenerPorId(id, authentication));
    }

    @PostMapping
    public ResponseEntity<IncidenciaResponse> crear(@Valid @RequestBody IncidenciaRequest request,
                                                    Authentication authentication) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(incidenciaService.crear(request, authentication));
    }

    @PatchMapping("/{id}/estado")
    public ResponseEntity<IncidenciaResponse> cambiarEstado(@PathVariable Long id,
                                                            @Valid @RequestBody CambioEstadoRequest request) {
        return ResponseEntity.ok(incidenciaService.cambiarEstado(id, request.getEstado()));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(@PathVariable Long id) {
        incidenciaService.eliminar(id);
        return ResponseEntity.noContent().build();
    }
}

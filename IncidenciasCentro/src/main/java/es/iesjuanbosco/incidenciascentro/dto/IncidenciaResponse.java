package es.iesjuanbosco.incidenciascentro.dto;

import es.iesjuanbosco.incidenciascentro.entity.EstadoIncidencia;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IncidenciaResponse {
    private Long id;
    private String titulo;
    private String descripcion;
    private LocalDateTime fechaCreacion;
    private EstadoIncidencia estado;
    private Long autorId;
    private String autorNombre;
    private String autorEmail;
}

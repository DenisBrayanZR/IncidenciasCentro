package es.iesjuanbosco.incidenciascentro.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CambioEstadoRequest {

    @NotBlank(message = "El estado es obligatorio")
    private String estado;
}

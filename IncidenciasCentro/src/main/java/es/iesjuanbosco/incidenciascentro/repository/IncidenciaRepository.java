package es.iesjuanbosco.incidenciascentro.repository;

import es.iesjuanbosco.incidenciascentro.entity.Incidencia;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface IncidenciaRepository extends JpaRepository<Incidencia, Long> {
    List<Incidencia> findByAutorId(Long autorId);
}

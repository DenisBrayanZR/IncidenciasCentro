package es.iesjuanbosco.incidenciascentro.exception;

public class EmailRepetidoException extends RuntimeException {
    public EmailRepetidoException() {
        super("El email ya está registrado");
    }
}

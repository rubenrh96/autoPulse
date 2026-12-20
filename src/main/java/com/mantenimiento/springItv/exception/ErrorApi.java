package com.mantenimiento.springItv.exception;

import org.springframework.http.HttpStatus;

/**
 * Un error que la API explica con su código y un mensaje para la persona ({"error": "..."}),
 * en vez de acabar en el 500 genérico.
 */
public class ErrorApi extends RuntimeException {

    private final HttpStatus estado;

    public ErrorApi(HttpStatus estado, String mensaje) {
        super(mensaje);
        this.estado = estado;
    }

    public HttpStatus getEstado() {
        return estado;
    }
}

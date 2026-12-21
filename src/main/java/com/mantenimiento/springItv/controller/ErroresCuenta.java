package com.mantenimiento.springItv.controller;

import com.mantenimiento.springItv.exception.ErrorApi;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Errores de CuentaRestController y PlanRestController con su mensaje, en vez del 400 vacío. Va aquí, en el paquete
 * controller, porque GlobalExceptionHandler (paquete exception) no se carga en la aplicación real.
 * Se limita a estos controladores para no cambiar cómo responden los demás.
 */
@RestControllerAdvice(assignableTypes = {CuentaRestController.class, PlanRestController.class})
public class ErroresCuenta {

    @ExceptionHandler(ErrorApi.class)
    public ResponseEntity<Map<String, String>> errorApi(ErrorApi e) {
        return ResponseEntity.status(e.getEstado()).body(Map.of("error", e.getMessage()));
    }

    /** Campos que no valen: 400 con {"campo": "qué falta"}, para señalarlo en el formulario. */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, String>> datosNoValidos(MethodArgumentNotValidException e) {
        Map<String, String> errores = new LinkedHashMap<>();
        for (FieldError campo : e.getBindingResult().getFieldErrors()) {
            errores.putIfAbsent(campo.getField(), campo.getDefaultMessage());
        }
        return ResponseEntity.badRequest().body(errores);
    }
}

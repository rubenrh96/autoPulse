package com.mantenimiento.springItv.controller;

import com.mantenimiento.springItv.dto.NotaTallerRequestDto;
import com.mantenimiento.springItv.dto.RecogerVisitaRequestDto;
import com.mantenimiento.springItv.dto.VisitaTallerDto;
import com.mantenimiento.springItv.dto.VisitaTallerRequestDto;
import com.mantenimiento.springItv.exception.ErrorApi;
import com.mantenimiento.springItv.secutity.CustomUserDetails;
import com.mantenimiento.springItv.services.VisitaTallerService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.validation.Valid;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Visitas al taller: dejar el coche, apuntar lo que te dicen y recogerlo. Lo que no es del
 * usuario da 404, igual que si no existiera. Las reglas están en VisitaTallerService.
 *
 * Los errores se responden aquí mismo y no en GlobalExceptionHandler: ese no se carga en la
 * aplicación real (el @ComponentScan de SpringItvApplication no incluye el paquete exception).
 */
@RestController
@RequestMapping("/api")
public class VisitaTallerRestController {

    @Autowired
    private VisitaTallerService servicio;

    /** Las visitas abiertas de todos tus coches (para el Inicio, el menú y los avisos). */
    @GetMapping("/visitas/abiertas")
    public List<VisitaTallerDto> abiertas(@AuthenticationPrincipal CustomUserDetails user) {
        return servicio.abiertasDeUsuario(id(user));
    }

    @GetMapping("/coches/{matricula}/visitas")
    public List<VisitaTallerDto> deCoche(@PathVariable String matricula,
                                         @AuthenticationPrincipal CustomUserDetails user) {
        return servicio.listarDeCoche(matricula, id(user));
    }

    @PostMapping("/coches/{matricula}/visitas")
    public ResponseEntity<VisitaTallerDto> abrir(@PathVariable String matricula,
                                                 @Valid @RequestBody VisitaTallerRequestDto datos,
                                                 @AuthenticationPrincipal CustomUserDetails user) {
        return ResponseEntity.status(HttpStatus.CREATED).body(servicio.abrir(matricula, id(user), datos));
    }

    @GetMapping("/visitas/{id}")
    public VisitaTallerDto obtener(@PathVariable Integer id, @AuthenticationPrincipal CustomUserDetails user) {
        return servicio.obtener(id, id(user));
    }

    @PutMapping("/visitas/{id}")
    public VisitaTallerDto actualizar(@PathVariable Integer id,
                                      @Valid @RequestBody VisitaTallerRequestDto datos,
                                      @AuthenticationPrincipal CustomUserDetails user) {
        return servicio.actualizar(id, id(user), datos);
    }

    @PostMapping("/visitas/{id}/notas")
    public VisitaTallerDto anadirNota(@PathVariable Integer id,
                                      @Valid @RequestBody NotaTallerRequestDto datos,
                                      @AuthenticationPrincipal CustomUserDetails user) {
        return servicio.anadirNota(id, id(user), datos);
    }

    @DeleteMapping("/visitas/{id}/notas/{idNota}")
    public VisitaTallerDto borrarNota(@PathVariable Integer id, @PathVariable Integer idNota,
                                      @AuthenticationPrincipal CustomUserDetails user) {
        return servicio.borrarNota(id, idNota, id(user));
    }

    /** Recoger el coche: cada trabajo se guarda como un mantenimiento y la visita se cierra. */
    @PostMapping("/visitas/{id}/recoger")
    public VisitaTallerDto recoger(@PathVariable Integer id,
                                   @Valid @RequestBody RecogerVisitaRequestDto datos,
                                   @AuthenticationPrincipal CustomUserDetails user) {
        return servicio.recoger(id, id(user), datos);
    }

    /** Borra la visita y sus novedades; los mantenimientos que creó se quedan. */
    @DeleteMapping("/visitas/{id}")
    public ResponseEntity<Void> borrar(@PathVariable Integer id, @AuthenticationPrincipal CustomUserDetails user) {
        servicio.borrar(id, id(user));
        return ResponseEntity.noContent().build();
    }

    /** «Ya está en el taller», «no la encontramos»…: su código y {"error": "mensaje"}. */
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

    private static Long id(CustomUserDetails user) {
        return user.getUsuario().getId();
    }
}

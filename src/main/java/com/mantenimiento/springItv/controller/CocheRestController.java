package com.mantenimiento.springItv.controller;

import javax.validation.Valid;
import com.mantenimiento.springItv.dto.CocheDto;
import com.mantenimiento.springItv.entities.CocheEntity;
import com.mantenimiento.springItv.entities.UsuarioEntity;
import com.mantenimiento.springItv.secutity.CustomUserDetails;
import com.mantenimiento.springItv.services.CocheService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/coches")
public class CocheRestController {

    @Autowired
    private CocheService cocheService;

    @GetMapping
    public ResponseEntity<List<CocheDto>> listarCoches(@AuthenticationPrincipal CustomUserDetails user) {
        UsuarioEntity usuario = user.getUsuario();
        List<CocheEntity> coches = cocheService.listarCochesPorUsuario(usuario.getId());
        List<CocheDto> respuesta = coches.stream()
                .map(this::toDto)
                .collect(Collectors.toList());
        return ResponseEntity.ok(respuesta);
    }

    @GetMapping("/{matricula}")
    public ResponseEntity<CocheDto> obtenerCoche(@PathVariable String matricula,
                                                 @AuthenticationPrincipal CustomUserDetails user) {
        UsuarioEntity usuario = user.getUsuario();
        Optional<CocheEntity> cocheOpt = cocheService.obtenerPorId(matricula);

        if (cocheOpt.isEmpty() || !perteneceAlUsuario(cocheOpt.get(), usuario)) {
            return ResponseEntity.notFound().build();
        }

        return ResponseEntity.ok(toDto(cocheOpt.get()));
    }

    @PostMapping
    public ResponseEntity<?> crearCoche(@Valid @RequestBody CocheDto dto,
                                        @AuthenticationPrincipal CustomUserDetails user) {
        UsuarioEntity usuario = user.getUsuario();

        // La matrícula es el id: sin esta comprobación, save() sobrescribía el coche existente
        // (aunque fuera de otro usuario) y se lo pasaba a quien hacía el alta, con su historial.
        if (cocheService.obtenerPorId(dto.getMatricula()).isPresent()) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("error", "Ya hay un coche con la matrícula " + dto.getMatricula() + "."));
        }

        CocheEntity coche = new CocheEntity();
        coche.setMatricula(dto.getMatricula());
        coche.setMarca(dto.getMarca());
        coche.setModelo(dto.getModelo());
        coche.setColor(dto.getColor());
        coche.setCv(dto.getCv());
        coche.setAno(dto.getAno());
        coche.setKilometros(dto.getKilometros());
        coche.setKmActualizados(LocalDate.now());
        coche.setUsuario(usuario);

        CocheEntity guardado = cocheService.guardarCoche(coche);
        return ResponseEntity.ok(toDto(guardado));
    }

    @PutMapping("/{matricula}")
    public ResponseEntity<CocheDto> actualizarCoche(@PathVariable String matricula,
                                                    @Valid @RequestBody CocheDto dto,
                                                    @AuthenticationPrincipal CustomUserDetails user) {
        UsuarioEntity usuario = user.getUsuario();
        Optional<CocheEntity> cocheOpt = cocheService.obtenerPorId(matricula);

        if (cocheOpt.isEmpty() || !perteneceAlUsuario(cocheOpt.get(), usuario)) {
            return ResponseEntity.notFound().build();
        }

        CocheEntity coche = cocheOpt.get();
        coche.setMarca(dto.getMarca());
        coche.setModelo(dto.getModelo());
        coche.setColor(dto.getColor());
        coche.setCv(dto.getCv());
        coche.setAno(dto.getAno());
        if (coche.getKilometros() != dto.getKilometros()) {
            coche.setKilometros(dto.getKilometros());
            coche.setKmActualizados(LocalDate.now());
        }

        CocheEntity actualizado = cocheService.guardarCoche(coche);
        return ResponseEntity.ok(toDto(actualizado));
    }

    @DeleteMapping("/{matricula}")
    public ResponseEntity<Void> eliminarCoche(@PathVariable String matricula,
                                              @AuthenticationPrincipal CustomUserDetails user) {
        UsuarioEntity usuario = user.getUsuario();
        Optional<CocheEntity> cocheOpt = cocheService.obtenerPorId(matricula);

        if (cocheOpt.isEmpty() || !perteneceAlUsuario(cocheOpt.get(), usuario)) {
            return ResponseEntity.notFound().build();
        }

        cocheService.eliminarCoche(matricula);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/{matricula}/kilometros")
    public ResponseEntity<CocheDto> actualizarKilometros(@PathVariable String matricula,
                                                         @RequestParam int kilometros,
                                                         @AuthenticationPrincipal CustomUserDetails user) {
        UsuarioEntity usuario = user.getUsuario();
        Optional<CocheEntity> cocheOpt = cocheService.obtenerPorId(matricula);

        if (cocheOpt.isEmpty() || !perteneceAlUsuario(cocheOpt.get(), usuario)) {
            return ResponseEntity.notFound().build();
        }

        if (kilometros < 0) {
            return ResponseEntity.badRequest().build();
        }
        CocheEntity coche = cocheOpt.get();
        coche.setKilometros(kilometros);
        // Aunque no cambien: confirmar los km de hoy también cuenta como «puestos al día».
        coche.setKmActualizados(LocalDate.now());
        CocheEntity actualizado = cocheService.guardarCoche(coche);

        return ResponseEntity.ok(toDto(actualizado));
    }

    private boolean perteneceAlUsuario(CocheEntity coche, UsuarioEntity usuario) {
        return coche.getUsuario() != null && coche.getUsuario().getId().equals(usuario.getId());
    }

    private CocheDto toDto(CocheEntity coche) {
        CocheDto dto = new CocheDto();
        dto.setMatricula(coche.getMatricula());
        dto.setMarca(coche.getMarca());
        dto.setModelo(coche.getModelo());
        dto.setColor(coche.getColor());
        dto.setCv(coche.getCv());
        dto.setAno(coche.getAno());
        dto.setKilometros(coche.getKilometros());
        dto.setKmActualizados(coche.getKmActualizados() != null ? coche.getKmActualizados().toString() : null);
        return dto;
    }
}



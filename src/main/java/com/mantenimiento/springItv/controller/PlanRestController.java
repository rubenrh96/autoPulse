package com.mantenimiento.springItv.controller;

import com.mantenimiento.springItv.dto.PlanTareaDto;
import com.mantenimiento.springItv.dto.PlanTareaRequestDto;
import com.mantenimiento.springItv.entities.CocheEntity;
import com.mantenimiento.springItv.exception.ErrorApi;
import com.mantenimiento.springItv.secutity.CustomUserDetails;
import com.mantenimiento.springItv.services.CocheService;
import com.mantenimiento.springItv.services.PlanService;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.validation.Valid;
import java.time.LocalDate;
import java.util.List;

/**
 * El plan de mantenimiento de un coche.
 * GET /api/coches/{matricula}/plan           -> las tareas con cuándo tocan
 * PUT /api/coches/{matricula}/plan/{clave}   -> cambiar cada cuánto, apagarla o «la última vez fue…»
 */
@RestController
@RequestMapping("/api/coches/{matricula}/plan")
public class PlanRestController {

    private final PlanService planService;
    private final CocheService cocheService;

    public PlanRestController(PlanService planService, CocheService cocheService) {
        this.planService = planService;
        this.cocheService = cocheService;
    }

    @GetMapping
    public List<PlanTareaDto> plan(@PathVariable String matricula,
                                   @AuthenticationPrincipal CustomUserDetails user) {
        return planService.plan(cocheDe(matricula, user), LocalDate.now());
    }

    @PutMapping("/{clave}")
    public PlanTareaDto guardar(@PathVariable String matricula, @PathVariable String clave,
                                @Valid @RequestBody PlanTareaRequestDto datos,
                                @AuthenticationPrincipal CustomUserDetails user) {
        return planService.guardar(cocheDe(matricula, user), clave, datos, LocalDate.now());
    }

    private CocheEntity cocheDe(String matricula, CustomUserDetails user) {
        return cocheService.obtenerPorId(matricula)
                .filter(c -> c.getUsuario() != null && c.getUsuario().getId().equals(user.getUsuario().getId()))
                .orElseThrow(() -> new ErrorApi(HttpStatus.NOT_FOUND, "No encontramos ese coche."));
    }
}

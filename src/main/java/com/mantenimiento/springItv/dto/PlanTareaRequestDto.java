package com.mantenimiento.springItv.dto;

import lombok.Getter;
import lombok.Setter;

import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import javax.validation.constraints.PastOrPresent;
import java.time.LocalDate;

/** Cambiar una tarea del plan: cada cuánto, si se vigila y «la última vez fue…». */
@Getter
@Setter
public class PlanTareaRequestDto {

    private boolean activa = true;

    @Min(value = 500, message = "Pon al menos 500 km")
    @Max(value = 500_000, message = "Como mucho 500.000 km")
    private Integer cadaKm;

    @Min(value = 1, message = "Pon al menos 1 mes")
    @Max(value = 240, message = "Como mucho 240 meses (20 años)")
    private Integer cadaMeses;

    @Min(value = 0, message = "Los km no pueden ser negativos")
    private Integer ultimoKm;

    @PastOrPresent(message = "La fecha no puede ser futura")
    private LocalDate ultimaFecha;
}

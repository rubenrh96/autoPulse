package com.mantenimiento.springItv.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import javax.validation.constraints.DecimalMin;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Size;

/** Una novedad: lo que te han dicho y, si cambia, el nuevo presupuesto. */
@Getter
@Setter
@NoArgsConstructor
public class NotaTallerRequestDto {

    @NotBlank(message = "Escribe lo que te han dicho")
    @Size(max = 1000, message = "El texto es demasiado largo")
    private String texto;

    @DecimalMin(value = "0", message = "El importe no puede ser negativo")
    private Double importe;
}

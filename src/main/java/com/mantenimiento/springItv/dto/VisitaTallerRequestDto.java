package com.mantenimiento.springItv.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import javax.validation.constraints.DecimalMin;
import javax.validation.constraints.Min;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Pattern;
import javax.validation.constraints.Size;

/** Para dejar el coche en el taller o corregir los datos de la visita. */
@Getter
@Setter
@NoArgsConstructor
public class VisitaTallerRequestDto {

    @Size(max = 120, message = "El nombre del taller es demasiado largo")
    private String taller;

    @Size(max = 30, message = "El teléfono es demasiado largo")
    private String telefono;

    @NotBlank(message = "Pon el día en que lo dejas")
    private String fechaEntrada;

    /** Si no viene, se toman los km que tiene apuntados el coche. */
    @Min(value = 0, message = "Los kilómetros no pueden ser negativos")
    private Integer kmEntrada;

    @NotBlank(message = "Cuenta qué le pasa o qué le van a hacer")
    @Size(max = 1000, message = "El texto es demasiado largo")
    private String motivo;

    private String fechaPrevista;

    @DecimalMin(value = "0", message = "El presupuesto no puede ser negativo")
    private Double presupuesto;

    /** Solo al corregir: EN_TALLER o LISTO. RECOGIDO se pone al recogerlo. */
    @Pattern(regexp = "EN_TALLER|LISTO", message = "El estado solo puede ser EN_TALLER o LISTO")
    private String estado;
}

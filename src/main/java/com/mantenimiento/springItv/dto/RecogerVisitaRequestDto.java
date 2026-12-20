package com.mantenimiento.springItv.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import javax.validation.Valid;
import javax.validation.constraints.DecimalMin;
import javax.validation.constraints.Min;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotEmpty;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Size;
import java.util.ArrayList;
import java.util.List;

/** Al recoger el coche: qué te han hecho (una línea por trabajo) y lo que has pagado. */
@Getter
@Setter
@NoArgsConstructor
public class RecogerVisitaRequestDto {

    @NotBlank(message = "Pon el día en que lo recoges")
    private String fechaSalida;

    /** Km al recogerlo. Si no viene, los de la entrada. */
    @Min(value = 0, message = "Los kilómetros no pueden ser negativos")
    private Integer km;

    private boolean pagado = true;

    @NotEmpty(message = "Apunta al menos un trabajo")
    @Valid
    private List<Trabajo> trabajos = new ArrayList<>();

    @Getter
    @Setter
    @NoArgsConstructor
    public static class Trabajo {
        @NotBlank(message = "Describe el trabajo")
        @Size(max = 500, message = "La descripción es demasiado larga")
        private String descripcion;

        @DecimalMin(value = "0", message = "El precio no puede ser negativo")
        private double precio;

        @NotNull(message = "Elige el tipo de trabajo")
        private Long idCategoria;
    }
}

package com.mantenimiento.springItv.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Size;

@Getter
@Setter
@NoArgsConstructor
public class NuevaClaveRequestDto {

    @NotBlank(message = "Falta el código del enlace. Ábrelo otra vez desde el correo.")
    private String codigo;

    @NotBlank(message = "Escribe la contraseña nueva")
    @Size(min = 6, message = "La contraseña debe tener al menos 6 caracteres")
    private String password;
}

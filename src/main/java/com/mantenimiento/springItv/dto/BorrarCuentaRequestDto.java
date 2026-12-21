package com.mantenimiento.springItv.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import javax.validation.constraints.NotBlank;

@Getter
@Setter
@NoArgsConstructor
public class BorrarCuentaRequestDto {

    @NotBlank(message = "Escribe tu contraseña para confirmar")
    private String password;
}

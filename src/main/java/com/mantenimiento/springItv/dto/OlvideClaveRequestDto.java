package com.mantenimiento.springItv.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import javax.validation.constraints.Email;
import javax.validation.constraints.NotBlank;

@Getter
@Setter
@NoArgsConstructor
public class OlvideClaveRequestDto {

    @NotBlank(message = "Escribe el email de tu cuenta")
    @Email(message = "Ese email no es válido")
    private String email;
}

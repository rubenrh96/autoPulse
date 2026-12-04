package com.mantenimiento.springItv.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import javax.validation.constraints.NotBlank;

@Getter
@Setter
@NoArgsConstructor
public class RenovarRequestDto {

    @NotBlank(message = "Falta el token de renovación")
    private String tokenRenovacion;
}

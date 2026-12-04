package com.mantenimiento.springItv.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class AuthResponseDto {

    private final String accessToken;
    private final String tokenType;
    private final UsuarioDto usuario;
    /** Sirve 30 días para pedir una sesión nueva en /api/auth/renovar sin la contraseña. */
    private final String tokenRenovacion;
}

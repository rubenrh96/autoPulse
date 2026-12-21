package com.mantenimiento.springItv.secutity;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.Optional;

/**
 * Dos tipos de token, firmados con la misma clave:
 * - de sesión (24 h): el que va en "Authorization: Bearer" en cada petición.
 * - de renovación (30 días): solo sirve en /api/auth/renovar para pedir una sesión nueva sin
 *   volver a escribir la contraseña. Lleva el claim tipo=renovacion y no vale como sesión.
 */
@Component
public class JwtTokenProvider {

    private static final String CLAIM_TIPO = "tipo";
    private static final String TIPO_RENOVACION = "renovacion";

    @Value("${app.jwt.secret}")
    private String jwtSecret;

    private static final long JWT_EXPIRATION_MS = 1000L * 60 * 60 * 24; // 24 horas
    private static final long RENOVACION_EXPIRATION_MS = 1000L * 60 * 60 * 24 * 30; // 30 días

    public String generarToken(String username) {
        Date ahora = new Date();
        return Jwts.builder()
                .setSubject(username)
                .setIssuedAt(ahora)
                .setExpiration(new Date(ahora.getTime() + JWT_EXPIRATION_MS))
                .signWith(SignatureAlgorithm.HS512, jwtSecret)
                .compact();
    }

    public String generarTokenRenovacion(String username) {
        Date ahora = new Date();
        return Jwts.builder()
                .setSubject(username)
                .claim(CLAIM_TIPO, TIPO_RENOVACION)
                .setIssuedAt(ahora)
                .setExpiration(new Date(ahora.getTime() + RENOVACION_EXPIRATION_MS))
                .signWith(SignatureAlgorithm.HS512, jwtSecret)
                .compact();
    }

    public String obtenerUsernameDeToken(String token) {
        return leer(token).getSubject();
    }

    /** Token de sesión válido. Un token de renovación no vale como sesión. */
    public boolean validarToken(String token) {
        try {
            return !TIPO_RENOVACION.equals(leer(token).get(CLAIM_TIPO));
        } catch (Exception ex) {
            return false;
        }
    }

    /** Usuario de un token de renovación válido y sin caducar; vacío si no lo es. */
    public Optional<String> usuarioDeTokenRenovacion(String token) {
        try {
            Claims claims = leer(token);
            return TIPO_RENOVACION.equals(claims.get(CLAIM_TIPO))
                    ? Optional.ofNullable(claims.getSubject())
                    : Optional.empty();
        } catch (Exception ex) {
            return Optional.empty();
        }
    }

    /**
     * Si el token sigue valiendo para una cuenta cuya contraseña se cambió en claveCambiada.
     * La hora del token va en segundos, por eso se compara con el cambio redondeado al segundo.
     */
    public boolean emitidoDespuesDe(String token, Instant claveCambiada) {
        if (claveCambiada == null) {
            return true;
        }
        try {
            Date emitido = leer(token).getIssuedAt();
            return emitido != null
                    && !emitido.toInstant().isBefore(claveCambiada.truncatedTo(ChronoUnit.SECONDS));
        } catch (Exception ex) {
            return false;
        }
    }

    private Claims leer(String token) {
        return Jwts.parser().setSigningKey(jwtSecret).parseClaimsJws(token).getBody();
    }
}

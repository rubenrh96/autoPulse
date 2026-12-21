package com.mantenimiento.springItv.secutity;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Al cambiar la contraseña, los tokens de antes (sesión y renovación) dejan de valer. */
class JwtTokenProviderTest {

    private final JwtTokenProvider jwt = new JwtTokenProvider();

    JwtTokenProviderTest() {
        ReflectionTestUtils.setField(jwt, "jwtSecret", "secreto-solo-para-tests");
    }

    @Test
    void sinCambioDeContrasenaTodoVale() {
        assertTrue(jwt.emitidoDespuesDe(jwt.generarToken("ana"), null));
        assertTrue(jwt.emitidoDespuesDe(jwt.generarTokenRenovacion("ana"), null));
    }

    @Test
    void lostokensDeAntesDelCambioNoValen() {
        String sesion = jwt.generarToken("ana");
        String renovacion = jwt.generarTokenRenovacion("ana");
        Instant cambio = Instant.now().plusSeconds(5);
        assertFalse(jwt.emitidoDespuesDe(sesion, cambio));
        assertFalse(jwt.emitidoDespuesDe(renovacion, cambio));
    }

    @Test
    void unTokenSacadoJustoDespuesDelCambioVale() {
        // El cambio y la entrada nueva pueden caer en el mismo segundo.
        Instant cambio = Instant.now();
        assertTrue(jwt.emitidoDespuesDe(jwt.generarToken("ana"), cambio));
    }

    @Test
    void unTokenRotoNoVale() {
        assertFalse(jwt.emitidoDespuesDe("esto-no-es-un-token", Instant.now().minusSeconds(60)));
    }
}

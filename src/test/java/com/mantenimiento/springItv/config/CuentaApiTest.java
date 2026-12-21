package com.mantenimiento.springItv.config;

import com.mantenimiento.springItv.controller.CuentaRestController;
import com.mantenimiento.springItv.entities.UsuarioEntity;
import com.mantenimiento.springItv.exception.ErrorApi;
import com.mantenimiento.springItv.repositories.UsuarioRepository;
import com.mantenimiento.springItv.secutity.JwtTokenProvider;
import com.mantenimiento.springItv.services.AlertasService;
import com.mantenimiento.springItv.services.CuentaService;
import com.mantenimiento.springItv.services.RecuperacionClaveService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Recuperar la contraseña y borrar la cuenta: sesión, validación y mensajes. */
@WebMvcTest(controllers = CuentaRestController.class)
@Import(JwtTokenProvider.class)
@TestPropertySource(properties = {
        "app.jwt.secret=secreto-solo-para-tests",
        "app.cors.allowed-origins=http://localhost:5173"
})
class CuentaApiTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JwtTokenProvider jwt;

    @Autowired
    private PasswordEncoder encoder;

    @MockBean
    private UsuarioRepository usuarioRepository;

    @MockBean
    private CuentaService cuentaService;

    @MockBean
    private RecuperacionClaveService recuperacion;

    @MockBean
    private AlertasService alertasService;

    @BeforeEach
    void usuarioDePrueba() {
        UsuarioEntity u = new UsuarioEntity();
        u.setId(7L);
        u.setUsername("prueba");
        u.setNombre("Prueba");
        u.setApellidos("Test");
        u.setEmail("prueba@ejemplo.test");
        u.setPassword(encoder.encode("buena123"));
        when(usuarioRepository.findByUsername("prueba")).thenReturn(u);
        when(usuarioRepository.findById(7L)).thenReturn(Optional.of(u));
    }

    private String token() {
        return "Bearer " + jwt.generarToken("prueba");
    }

    @Test
    void olvideClaveSinSesionDaSiempreElMismoMensaje() throws Exception {
        mvc.perform(post("/api/auth/olvide-clave").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"quien@sea.com\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mensaje").value(CuentaRestController.PEDIDO));
        verify(recuperacion).pedir("quien@sea.com");
    }

    @Test
    void olvideClaveConUnEmailMalEscritoSenalaElCampo() throws Exception {
        mvc.perform(post("/api/auth/olvide-clave").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"esto no\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.email").value("Ese email no es válido"));
    }

    @Test
    void sinCorreoConfiguradoLoExplica() throws Exception {
        doThrow(new ErrorApi(HttpStatus.SERVICE_UNAVAILABLE, RecuperacionClaveService.SIN_CORREO))
                .when(recuperacion).pedir(anyString());
        mvc.perform(post("/api/auth/olvide-clave").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"ana@ejemplo.com\"}"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.error").value(RecuperacionClaveService.SIN_CORREO));
    }

    @Test
    void nuevaClaveCortaSenalaElCampo() throws Exception {
        mvc.perform(post("/api/auth/nueva-clave").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"codigo\":\"abc\",\"password\":\"123\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.password").value("La contraseña debe tener al menos 6 caracteres"));
        verifyNoInteractions(recuperacion);
    }

    @Test
    void nuevaClaveConEnlaceCaducadoLoExplica() throws Exception {
        doThrow(new ErrorApi(HttpStatus.BAD_REQUEST, RecuperacionClaveService.ENLACE_NO_VALE))
                .when(recuperacion).cambiar(anyString(), anyString());
        mvc.perform(post("/api/auth/nueva-clave").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"codigo\":\"abc\",\"password\":\"nueva456\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value(RecuperacionClaveService.ENLACE_NO_VALE));
    }

    @Test
    void borrarSinSesionDa401() throws Exception {
        mvc.perform(post("/api/cuenta/borrar").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"password\":\"buena123\"}"))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(cuentaService);
    }

    @Test
    void borrarConLaContrasenaMalNoBorraNada() throws Exception {
        mvc.perform(post("/api/cuenta/borrar").header("Authorization", token())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"password\":\"mala\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.password").value("La contraseña no es correcta."));
        verify(cuentaService, never()).borrar(anyLong());
    }

    @Test
    void borrarSinContrasenaLaPide() throws Exception {
        mvc.perform(post("/api/cuenta/borrar").header("Authorization", token())
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.password").value("Escribe tu contraseña para confirmar"));
    }

    @Test
    void borrarConLaContrasenaBienBorraLaCuenta() throws Exception {
        mvc.perform(post("/api/cuenta/borrar").header("Authorization", token())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"password\":\"buena123\"}"))
                .andExpect(status().isNoContent());
        verify(cuentaService).borrar(7L);
    }

    @Test
    void sinSesionSePuedeSaberSiHayRecuperacionPorCorreo() throws Exception {
        when(recuperacion.disponible()).thenReturn(false);
        mvc.perform(get("/api/auth/olvide-clave"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.disponible").value(false));
        when(recuperacion.disponible()).thenReturn(true);
        mvc.perform(get("/api/auth/olvide-clave"))
                .andExpect(jsonPath("$.disponible").value(true));
    }

    @Test
    void unaSesionAbiertaAntesDeCambiarLaContrasenaYaNoVale() throws Exception {
        String vieja = token();
        usuarioRepository.findByUsername("prueba").setClaveCambiada(Instant.now().plusSeconds(5));
        mvc.perform(post("/api/cuenta/borrar").header("Authorization", vieja)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"password\":\"buena123\"}"))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(cuentaService);
    }

    @Test
    void unaSesionAbiertaDespuesDelCambioSiVale() throws Exception {
        usuarioRepository.findByUsername("prueba").setClaveCambiada(Instant.now().minusSeconds(60));
        mvc.perform(post("/api/cuenta/borrar").header("Authorization", token())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"password\":\"buena123\"}"))
                .andExpect(status().isNoContent());
    }

    @Test
    void unaSesionDeUnaCuentaBorradaDa401YNo500() throws Exception {
        when(usuarioRepository.findByUsername("prueba")).thenReturn(null);
        mvc.perform(post("/api/cuenta/borrar").header("Authorization", token())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"password\":\"buena123\"}"))
                .andExpect(status().isUnauthorized());
    }
}

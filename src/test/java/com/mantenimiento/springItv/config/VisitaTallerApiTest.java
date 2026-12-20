package com.mantenimiento.springItv.config;

import com.mantenimiento.springItv.controller.VisitaTallerRestController;
import com.mantenimiento.springItv.dto.VisitaTallerDto;
import com.mantenimiento.springItv.entities.UsuarioEntity;
import com.mantenimiento.springItv.exception.ErrorApi;
import com.mantenimiento.springItv.repositories.UsuarioRepository;
import com.mantenimiento.springItv.secutity.JwtTokenProvider;
import com.mantenimiento.springItv.services.AlertasService;
import com.mantenimiento.springItv.services.VisitaTallerService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** La capa web de las visitas al taller: sesión, validación y cómo llegan los errores. */
@WebMvcTest(controllers = VisitaTallerRestController.class)
@Import(JwtTokenProvider.class)
@TestPropertySource(properties = {
        "app.jwt.secret=secreto-solo-para-tests",
        "app.cors.allowed-origins=http://localhost:5173"
})
class VisitaTallerApiTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JwtTokenProvider jwt;

    @MockBean
    private UsuarioRepository usuarioRepository;

    @MockBean
    private VisitaTallerService servicio;

    /** Lo pide el interceptor de avisos de la web antigua, que se carga con cualquier controlador. */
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
        u.setPassword("x");
        when(usuarioRepository.findByUsername("prueba")).thenReturn(u);
    }

    private String token() {
        return "Bearer " + jwt.generarToken("prueba");
    }

    @Test
    void sinSesionDa401() throws Exception {
        mvc.perform(get("/api/visitas/abiertas")).andExpect(status().isUnauthorized());
    }

    @Test
    void abrirDevuelve201YUsaElUsuarioDeLaSesion() throws Exception {
        VisitaTallerDto dto = new VisitaTallerDto();
        dto.setIdVisita(3);
        dto.setEstado("EN_TALLER");
        when(servicio.abrir(eq("1111-AAA"), eq(7L), any())).thenReturn(dto);

        mvc.perform(post("/api/coches/1111-AAA/visitas").header("Authorization", token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fechaEntrada\":\"2026-12-14\",\"motivo\":\"Ruido al frenar\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.idVisita").value(3))
                .andExpect(jsonPath("$.estado").value("EN_TALLER"));
    }

    @Test
    void abrirSinMotivoDa400ConElCampo() throws Exception {
        mvc.perform(post("/api/coches/1111-AAA/visitas").header("Authorization", token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fechaEntrada\":\"2026-12-14\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.motivo").value("Cuenta qué le pasa o qué le van a hacer"));
        verify(servicio, never()).abrir(any(), anyLong(), any());
    }

    @Test
    void recogerSinTrabajosDa400() throws Exception {
        mvc.perform(post("/api/visitas/3/recoger").header("Authorization", token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fechaSalida\":\"2026-12-18\",\"trabajos\":[]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.trabajos").value("Apunta al menos un trabajo"));
        verify(servicio, never()).recoger(anyInt(), anyLong(), any());
    }

    @Test
    void recogerUnTrabajoSinTipoDa400() throws Exception {
        mvc.perform(post("/api/visitas/3/recoger").header("Authorization", token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fechaSalida\":\"2026-12-18\",\"trabajos\":[{\"descripcion\":\"Aceite\",\"precio\":50}]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$['trabajos[0].idCategoria']").value("Elige el tipo de trabajo"));
    }

    @Test
    void losErroresDelServicioLleganConSuCodigoYMensaje() throws Exception {
        when(servicio.abrir(eq("1111-AAA"), eq(7L), any()))
                .thenThrow(new ErrorApi(HttpStatus.CONFLICT, "El Ibiza ya está en el taller."));

        mvc.perform(post("/api/coches/1111-AAA/visitas").header("Authorization", token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fechaEntrada\":\"2026-12-14\",\"motivo\":\"Revisión\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("El Ibiza ya está en el taller."));
    }
}

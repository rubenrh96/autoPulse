package com.mantenimiento.springItv.config;

import com.mantenimiento.springItv.controller.PlanRestController;
import com.mantenimiento.springItv.entities.CocheEntity;
import com.mantenimiento.springItv.entities.UsuarioEntity;
import com.mantenimiento.springItv.exception.ErrorApi;
import com.mantenimiento.springItv.repositories.UsuarioRepository;
import com.mantenimiento.springItv.secutity.JwtTokenProvider;
import com.mantenimiento.springItv.services.AlertasService;
import com.mantenimiento.springItv.services.CocheService;
import com.mantenimiento.springItv.services.PlanService;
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

import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** El plan de mantenimiento por la API: solo el dueño del coche, y los errores explicados. */
@WebMvcTest(controllers = PlanRestController.class)
@Import(JwtTokenProvider.class)
@TestPropertySource(properties = {
        "app.jwt.secret=secreto-solo-para-tests",
        "app.cors.allowed-origins=http://localhost:5173"
})
class PlanApiTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JwtTokenProvider jwt;

    @MockBean
    private UsuarioRepository usuarioRepository;

    @MockBean
    private CocheService cocheService;

    @MockBean
    private PlanService planService;

    @MockBean
    private AlertasService alertasService;

    @BeforeEach
    void datos() {
        UsuarioEntity yo = usuario(7L, "prueba");
        UsuarioEntity otro = usuario(8L, "otro");
        when(usuarioRepository.findByUsername("prueba")).thenReturn(yo);
        when(cocheService.obtenerPorId("MIO")).thenReturn(Optional.of(coche("MIO", yo)));
        when(cocheService.obtenerPorId("AJENO")).thenReturn(Optional.of(coche("AJENO", otro)));
        when(planService.plan(any(), any())).thenReturn(List.of());
    }

    private static UsuarioEntity usuario(long id, String nombre) {
        UsuarioEntity u = new UsuarioEntity();
        u.setId(id);
        u.setUsername(nombre);
        u.setNombre(nombre);
        u.setApellidos("x");
        u.setEmail(nombre + "@ejemplo.test");
        u.setPassword("x");
        return u;
    }

    private static CocheEntity coche(String matricula, UsuarioEntity u) {
        CocheEntity c = new CocheEntity();
        c.setMatricula(matricula);
        c.setUsuario(u);
        return c;
    }

    private String token() {
        return "Bearer " + jwt.generarToken("prueba");
    }

    @Test
    void sinSesionDa401() throws Exception {
        mvc.perform(get("/api/coches/MIO/plan")).andExpect(status().isUnauthorized());
    }

    @Test
    void elPlanDeMiCoche() throws Exception {
        mvc.perform(get("/api/coches/MIO/plan").header("Authorization", token())).andExpect(status().isOk());
    }

    @Test
    void elDeOtraPersonaNoSeVe() throws Exception {
        mvc.perform(get("/api/coches/AJENO/plan").header("Authorization", token()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("No encontramos ese coche."));
        mvc.perform(put("/api/coches/AJENO/plan/FILTROS").header("Authorization", token())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"cadaKm\":30000}"))
                .andExpect(status().isNotFound());
        verify(planService, never()).guardar(any(), any(), any(), any());
    }

    @Test
    void valoresQueNoTienenSentidoSeSenalanEnSuCampo() throws Exception {
        mvc.perform(put("/api/coches/MIO/plan/FILTROS").header("Authorization", token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"cadaKm\":100,\"cadaMeses\":0,\"ultimaFecha\":\"2999-01-01\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.cadaKm").value("Pon al menos 500 km"))
                .andExpect(jsonPath("$.cadaMeses").value("Pon al menos 1 mes"))
                .andExpect(jsonPath("$.ultimaFecha").value("La fecha no puede ser futura"));
    }

    @Test
    void losErroresDelPlanLlevanSuMensaje() throws Exception {
        when(planService.guardar(any(), eq("FILTROS"), any(), any()))
                .thenThrow(new ErrorApi(HttpStatus.BAD_REQUEST, "Pon cada cuántos km, cada cuántos meses o las dos cosas."));
        mvc.perform(put("/api/coches/MIO/plan/FILTROS").header("Authorization", token())
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Pon cada cuántos km, cada cuántos meses o las dos cosas."));
    }
}

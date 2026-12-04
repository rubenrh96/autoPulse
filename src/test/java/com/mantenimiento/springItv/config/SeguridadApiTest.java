package com.mantenimiento.springItv.config;

import com.mantenimiento.springItv.controller.AuthRestController;
import com.mantenimiento.springItv.controller.CocheRestController;
import com.mantenimiento.springItv.entities.CocheEntity;
import com.mantenimiento.springItv.entities.UsuarioEntity;
import com.mantenimiento.springItv.repositories.UsuarioRepository;
import com.mantenimiento.springItv.secutity.JwtTokenProvider;
import com.mantenimiento.springItv.services.AlertasService;
import com.mantenimiento.springItv.services.CocheService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.web.servlet.ResultActions;
import com.jayway.jsonpath.JsonPath;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import java.util.Date;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextImpl;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.List;
import java.util.Optional;

import static org.hamcrest.Matchers.containsStringIgnoringCase;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Seguridad de la API sin base de datos: 401 en vez de redirigir al login antiguo, login con
 * credenciales malas y CORS para la web. La web Thymeleaf debe seguir redirigiendo.
 */
@WebMvcTest(controllers = {AuthRestController.class, CocheRestController.class})
@Import(JwtTokenProvider.class)
@TestPropertySource(properties = {
        "app.jwt.secret=secreto-solo-para-tests",
        "app.cors.allowed-origins=http://localhost:5173, https://web.ejemplo.test"
})
class SeguridadApiTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JwtTokenProvider jwt;

    @MockBean
    private UsuarioRepository usuarioRepository;

    @MockBean
    private CocheService cocheService;

    @MockBean
    private AlertasService alertasService;

    @BeforeEach
    void usuarioDePrueba() {
        UsuarioEntity u = new UsuarioEntity();
        u.setId(1L);
        u.setUsername("prueba");
        u.setNombre("Prueba");
        u.setApellidos("Test");
        u.setEmail("prueba@ejemplo.test");
        u.setPassword(new BCryptPasswordEncoder().encode("clave-correcta"));
        when(usuarioRepository.findByUsername("prueba")).thenReturn(u);
        when(cocheService.listarCochesPorUsuario(anyLong())).thenReturn(List.of());
    }

    @Test
    void sinTokenLaApiDevuelve401ConMensaje() throws Exception {
        mvc.perform(get("/api/coches").accept(MediaType.APPLICATION_JSON, MediaType.TEXT_PLAIN, MediaType.ALL))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("Tu sesión ha caducado. Vuelve a entrar."));
    }

    @Test
    void conTokenInvalidoLaApiDevuelve401() throws Exception {
        mvc.perform(get("/api/coches").header("Authorization", "Bearer abc.def.ghi"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void conTokenValidoLaApiResponde() throws Exception {
        mvc.perform(get("/api/coches").header("Authorization", "Bearer " + jwt.generarToken("prueba")))
                .andExpect(status().isOk());
    }

    @Test
    void loginConContrasenaMalaDevuelve401() throws Exception {
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"usernameOrEmail\":\"prueba\",\"password\":\"mala\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("Usuario o contraseña incorrectos."));
    }

    @Test
    void loginConUsuarioQueNoExisteDevuelveElMismo401() throws Exception {
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"usernameOrEmail\":\"nadie\",\"password\":\"mala\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("Usuario o contraseña incorrectos."));
    }

    @Test
    void loginCorrectoDevuelveToken() throws Exception {
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"usernameOrEmail\":\"prueba\",\"password\":\"clave-correcta\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.usuario.username").value("prueba"));
    }

    @Test
    void corsPermiteLaWebConfigurada() throws Exception {
        mvc.perform(options("/api/coches")
                        .header("Origin", "https://web.ejemplo.test")
                        .header("Access-Control-Request-Method", "GET")
                        .header("Access-Control-Request-Headers", "authorization"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "https://web.ejemplo.test"))
                .andExpect(header().string("Access-Control-Allow-Headers", containsStringIgnoringCase("authorization")));
    }

    @Test
    void corsRechazaOtrosOrigenes() throws Exception {
        mvc.perform(options("/api/coches")
                        .header("Origin", "https://otra-web.test")
                        .header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isForbidden());
    }

    @Test
    void laApiNoCreaSesionNiCookie() throws Exception {
        MvcResult r = mvc.perform(get("/api/coches").header("Authorization", "Bearer " + jwt.generarToken("prueba")))
                .andExpect(status().isOk())
                .andExpect(header().doesNotExist("Set-Cookie"))
                .andReturn();
        assertNull(r.getRequest().getSession(false), "La API no debe crear sesión");
    }

    @Test
    void unaSesionAutenticadaNoSirveEnLaApiSinToken() throws Exception {
        // Lo que antes dejaba la cookie JSESSIONID: un contexto autenticado guardado en la sesión.
        UserDetails u = User.withUsername("prueba").password("x").authorities("USER").build();
        SecurityContext contexto = new SecurityContextImpl(
                new UsernamePasswordAuthenticationToken(u, null, u.getAuthorities()));
        MockHttpSession sesion = new MockHttpSession();
        sesion.setAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY, contexto);

        mvc.perform(get("/api/coches").session(sesion))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void crearUnCocheConMatriculaExistenteDa409YNoLoSobrescribe() throws Exception {
        CocheEntity ajeno = new CocheEntity();
        ajeno.setMatricula("1234-ABC");
        when(cocheService.obtenerPorId("1234-ABC")).thenReturn(Optional.of(ajeno));

        mvc.perform(post("/api/coches").header("Authorization", "Bearer " + jwt.generarToken("prueba"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"matricula\":\"1234-ABC\",\"marca\":\"Seat\",\"modelo\":\"Ibiza\",\"ano\":2010,\"cv\":70,\"kilometros\":1000}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("Ya hay un coche con la matrícula 1234-ABC."));
        verify(cocheService, never()).guardarCoche(any());
    }

    /** Hace login y devuelve el token de renovación que da el servidor. */
    private String tokenRenovacionDeLogin() throws Exception {
        String cuerpo = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"usernameOrEmail\":\"prueba\",\"password\":\"clave-correcta\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenRenovacion").isNotEmpty())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(cuerpo, "$.tokenRenovacion");
    }

    private ResultActions renovar(String tokenRenovacion) throws Exception {
        return mvc.perform(post("/api/auth/renovar").contentType(MediaType.APPLICATION_JSON)
                .content("{\"tokenRenovacion\":\"" + tokenRenovacion + "\"}"));
    }

    @Test
    void conElTokenDeRenovacionSeObtieneUnaSesionNuevaQueFunciona() throws Exception {
        String cuerpo = renovar(tokenRenovacionDeLogin())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.usuario.username").value("prueba"))
                .andExpect(jsonPath("$.tokenRenovacion").isNotEmpty())
                .andReturn().getResponse().getContentAsString();
        String sesion = JsonPath.read(cuerpo, "$.accessToken");

        mvc.perform(get("/api/coches").header("Authorization", "Bearer " + sesion))
                .andExpect(status().isOk());
    }

    @Test
    void elTokenDeRenovacionNoSirveComoSesion() throws Exception {
        mvc.perform(get("/api/coches").header("Authorization", "Bearer " + tokenRenovacionDeLogin()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void unTokenDeSesionNoSirveParaRenovar() throws Exception {
        renovar(jwt.generarToken("prueba"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("Tu sesión ha caducado. Vuelve a entrar."));
    }

    @Test
    void unTokenDeRenovacionCaducadoOInventadoNoRenueva() throws Exception {
        String caducado = Jwts.builder()
                .setSubject("prueba")
                .claim("tipo", "renovacion")
                .setIssuedAt(new Date(System.currentTimeMillis() - 31L * 24 * 3600 * 1000))
                .setExpiration(new Date(System.currentTimeMillis() - 1000))
                .signWith(SignatureAlgorithm.HS512, "secreto-solo-para-tests")
                .compact();
        String firmadoConOtraClave = Jwts.builder()
                .setSubject("prueba")
                .claim("tipo", "renovacion")
                .setExpiration(new Date(System.currentTimeMillis() + 3600_000))
                .signWith(SignatureAlgorithm.HS512, "otra-clave")
                .compact();

        renovar(caducado).andExpect(status().isUnauthorized());
        renovar(firmadoConOtraClave).andExpect(status().isUnauthorized());
        renovar("basura").andExpect(status().isUnauthorized());
    }

    @Test
    void siElUsuarioYaNoExisteNoRenueva() throws Exception {
        renovar(jwt.generarTokenRenovacion("borrado")).andExpect(status().isUnauthorized());
    }

    @Test
    void registrarseConUnUsuarioQueYaExisteDa409YNoGuarda() throws Exception {
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"prueba\",\"email\":\"otro@ejemplo.test\",\"password\":\"123456\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("Ese nombre de usuario ya está en uso. Prueba con otro."));
        verify(usuarioRepository, never()).save(any());
    }

    @Test
    void registrarseConUnEmailQueYaExisteDa409YNoGuarda() throws Exception {
        when(usuarioRepository.findByEmail("prueba@ejemplo.test")).thenReturn(new UsuarioEntity());

        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"nuevo\",\"email\":\"prueba@ejemplo.test\",\"password\":\"123456\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("Ya hay una cuenta con ese email. Entra con ella o usa otro email."));
        verify(usuarioRepository, never()).save(any());
    }

    @Test
    void siLaBaseRechazaElAltaPorRepetidaDa409() throws Exception {
        // Dos altas iguales a la vez: las comprobaciones pasan, pero la base para la segunda.
        when(usuarioRepository.save(any())).thenThrow(new DataIntegrityViolationException("duplicada"));

        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"nuevo\",\"email\":\"nuevo@ejemplo.test\",\"password\":\"123456\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("Ese usuario o ese email ya están registrados."));
    }

    @Test
    void registrarseSinNombreNiApellidosFunciona() throws Exception {
        when(usuarioRepository.save(any())).thenAnswer(inv -> {
            UsuarioEntity u = inv.getArgument(0);
            u.setId(2L);
            return u;
        });

        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"nuevo\",\"email\":\"nuevo@ejemplo.test\",\"password\":\"123456\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("nuevo"))
                .andExpect(jsonPath("$.nombre").value(""))
                .andExpect(jsonPath("$.apellidos").value(""));
    }

    @Test
    void laWebAntiguaSigueRedirigiendoAlLogin() throws Exception {
        mvc.perform(get("/coches").accept(MediaType.TEXT_HTML))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/usuarios/login"));
    }
}

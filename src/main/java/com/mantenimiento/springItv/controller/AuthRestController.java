package com.mantenimiento.springItv.controller;

import javax.validation.Valid;
import com.mantenimiento.springItv.dto.*;
import com.mantenimiento.springItv.entities.UsuarioEntity;
import com.mantenimiento.springItv.repositories.UsuarioRepository;
import com.mantenimiento.springItv.secutity.CustomUserDetails;
import com.mantenimiento.springItv.secutity.JwtTokenProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.AuthenticationException;
import java.util.Map;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthRestController {

    @Autowired
    private AuthenticationManager authenticationManager;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private static final Map<String, String> CREDENCIALES_INCORRECTAS =
            Map.of("error", "Usuario o contraseña incorrectos.");

    @PostMapping("/login")
    public ResponseEntity<?> login(@Valid @RequestBody LoginRequestDto loginRequest) {
        String usernameOrEmail = loginRequest.getUsernameOrEmail();

        // Permitimos login por username o por email
        UsuarioEntity usuario = usuarioRepository.findByUsername(usernameOrEmail);
        if (usuario == null) {
            usuario = usuarioRepository.findByEmail(usernameOrEmail);
        }

        // Mismo 401 y mismo mensaje si no existe el usuario o falla la contraseña:
        // así no se puede averiguar qué usuarios existen.
        if (usuario == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(CREDENCIALES_INCORRECTAS);
        }

        Authentication authentication;
        try {
            authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(usuario.getUsername(), loginRequest.getPassword())
            );
        } catch (AuthenticationException e) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(CREDENCIALES_INCORRECTAS);
        }

        SecurityContextHolder.getContext().setAuthentication(authentication);

        return ResponseEntity.ok(sesionPara(usuario));
    }

    /**
     * Sesión nueva a partir del token de renovación (30 días), sin pedir la contraseña.
     * Devuelve también un token de renovación nuevo: mientras se use la app al menos una vez al
     * mes, la sesión no caduca.
     */
    @PostMapping("/renovar")
    public ResponseEntity<?> renovar(@Valid @RequestBody RenovarRequestDto request) {
        UsuarioEntity usuario = jwtTokenProvider.usuarioDeTokenRenovacion(request.getTokenRenovacion())
                .map(usuarioRepository::findByUsername)
                .filter(u -> jwtTokenProvider.emitidoDespuesDe(request.getTokenRenovacion(), u.getClaveCambiada()))
                .orElse(null);
        if (usuario == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("error", "Tu sesión ha caducado. Vuelve a entrar."));
        }
        return ResponseEntity.ok(sesionPara(usuario));
    }

    private AuthResponseDto sesionPara(UsuarioEntity usuario) {
        UsuarioDto usuarioDto = new UsuarioDto(
                usuario.getId(),
                usuario.getUsername(),
                usuario.getNombre(),
                usuario.getApellidos(),
                usuario.getEmail()
        );
        return new AuthResponseDto(
                jwtTokenProvider.generarToken(usuario.getUsername()),
                "Bearer",
                usuarioDto,
                jwtTokenProvider.generarTokenRenovacion(usuario.getUsername()));
    }

    @PostMapping("/register")
    public ResponseEntity<?> register(@Valid @RequestBody RegisterRequestDto request) {
        // Usuario y email son únicos en la base: sin estas comprobaciones, el alta repetida
        // reventaba al guardar y la API respondía un 500 genérico.
        if (usuarioRepository.findByUsername(request.getUsername()) != null) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("error", "Ese nombre de usuario ya está en uso. Prueba con otro."));
        }
        if (usuarioRepository.findByEmail(request.getEmail()) != null) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("error", "Ya hay una cuenta con ese email. Entra con ella o usa otro email."));
        }

        UsuarioEntity usuario = new UsuarioEntity();
        usuario.setUsername(request.getUsername());
        // Nombre y apellidos son opcionales en el alta, pero la columna no admite nulos.
        usuario.setNombre(request.getNombre() == null ? "" : request.getNombre());
        usuario.setApellidos(request.getApellidos() == null ? "" : request.getApellidos());
        usuario.setEmail(request.getEmail());
        usuario.setPassword(passwordEncoder.encode(request.getPassword()));

        UsuarioEntity guardado;
        try {
            guardado = usuarioRepository.save(usuario);
        } catch (DataIntegrityViolationException e) {
            // Dos altas iguales a la vez: la segunda la para la base.
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("error", "Ese usuario o ese email ya están registrados."));
        }

        UsuarioDto usuarioDto = new UsuarioDto(
                guardado.getId(),
                guardado.getUsername(),
                guardado.getNombre(),
                guardado.getApellidos(),
                guardado.getEmail()
        );

        return ResponseEntity.ok(usuarioDto);
    }

    @GetMapping("/me")
    public ResponseEntity<UsuarioDto> me() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof CustomUserDetails)) {
            return ResponseEntity.status(401).build();
        }

        CustomUserDetails userDetails = (CustomUserDetails) authentication.getPrincipal();
        UsuarioEntity usuario = userDetails.getUsuario();

        UsuarioDto usuarioDto = new UsuarioDto(
                usuario.getId(),
                usuario.getUsername(),
                usuario.getNombre(),
                usuario.getApellidos(),
                usuario.getEmail()
        );

        return ResponseEntity.ok(usuarioDto);
    }
}




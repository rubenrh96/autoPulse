package com.mantenimiento.springItv.controller;

import javax.validation.Valid;
import com.mantenimiento.springItv.dto.*;
import com.mantenimiento.springItv.entities.UsuarioEntity;
import com.mantenimiento.springItv.repositories.UsuarioRepository;
import com.mantenimiento.springItv.secutity.CustomUserDetails;
import com.mantenimiento.springItv.secutity.JwtTokenProvider;
import org.springframework.beans.factory.annotation.Autowired;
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

        String token = jwtTokenProvider.generarToken(usuario.getUsername());

        UsuarioDto usuarioDto = new UsuarioDto(
                usuario.getId(),
                usuario.getUsername(),
                usuario.getNombre(),
                usuario.getApellidos(),
                usuario.getEmail()
        );

        AuthResponseDto response = new AuthResponseDto(token, "Bearer", usuarioDto);

        return ResponseEntity.ok(response);
    }

    @PostMapping("/register")
    public ResponseEntity<UsuarioDto> register(@Valid @RequestBody RegisterRequestDto request) {
        // Podrías añadir validaciones extra (existencia de username/email, etc.)
        UsuarioEntity usuario = new UsuarioEntity();
        usuario.setUsername(request.getUsername());
        usuario.setNombre(request.getNombre());
        usuario.setApellidos(request.getApellidos());
        usuario.setEmail(request.getEmail());
        usuario.setPassword(passwordEncoder.encode(request.getPassword()));

        UsuarioEntity guardado = usuarioRepository.save(usuario);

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




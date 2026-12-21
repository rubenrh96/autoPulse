package com.mantenimiento.springItv.controller;

import com.mantenimiento.springItv.dto.BorrarCuentaRequestDto;
import com.mantenimiento.springItv.dto.NuevaClaveRequestDto;
import com.mantenimiento.springItv.dto.OlvideClaveRequestDto;
import com.mantenimiento.springItv.entities.UsuarioEntity;
import com.mantenimiento.springItv.repositories.UsuarioRepository;
import com.mantenimiento.springItv.secutity.CustomUserDetails;
import com.mantenimiento.springItv.services.CuentaService;
import com.mantenimiento.springItv.services.RecuperacionClaveService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.validation.Valid;
import java.util.Map;

/**
 * La cuenta: recuperar la contraseña por correo (sin sesión, bajo /api/auth) y borrar la cuenta
 * entera (con sesión y con la contraseña). Los errores los responde ErroresCuenta.
 */
@RestController
@RequestMapping("/api")
public class CuentaRestController {

    public static final String PEDIDO =
            "Si hay una cuenta con ese email, te acabamos de mandar un enlace para poner una contraseña nueva. "
                    + "Mira también en la carpeta de spam.";

    private final CuentaService cuentaService;
    private final RecuperacionClaveService recuperacion;
    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;

    public CuentaRestController(CuentaService cuentaService, RecuperacionClaveService recuperacion,
                                UsuarioRepository usuarioRepository, PasswordEncoder passwordEncoder) {
        this.cuentaService = cuentaService;
        this.recuperacion = recuperacion;
        this.usuarioRepository = usuarioRepository;
        this.passwordEncoder = passwordEncoder;
    }

    /** Si se puede recuperar la contraseña por correo; la web y la app esconden el enlace si no. */
    @GetMapping("/auth/olvide-clave")
    public Map<String, Boolean> recuperarDisponible() {
        return Map.of("disponible", recuperacion.disponible());
    }

    /** Siempre la misma respuesta, exista o no la cuenta. */
    @PostMapping("/auth/olvide-clave")
    public Map<String, String> olvideClave(@Valid @RequestBody OlvideClaveRequestDto datos) {
        recuperacion.pedir(datos.getEmail());
        return Map.of("mensaje", PEDIDO);
    }

    @PostMapping("/auth/nueva-clave")
    public Map<String, String> nuevaClave(@Valid @RequestBody NuevaClaveRequestDto datos) {
        recuperacion.cambiar(datos.getCodigo(), datos.getPassword());
        return Map.of("mensaje", "Listo. Ya puedes entrar con tu contraseña nueva.");
    }

    /** Borra la cuenta y todo lo apuntado. Pide la contraseña para que no se haga sin querer. */
    @PostMapping("/cuenta/borrar")
    public ResponseEntity<?> borrar(@Valid @RequestBody BorrarCuentaRequestDto datos,
                                    @AuthenticationPrincipal CustomUserDetails user) {
        UsuarioEntity usuario = usuarioRepository.findById(user.getUsuario().getId()).orElse(null);
        if (usuario == null || !passwordEncoder.matches(datos.getPassword(), usuario.getPassword())) {
            return ResponseEntity.badRequest().body(Map.of("password", "La contraseña no es correcta."));
        }
        cuentaService.borrar(usuario.getId());
        return ResponseEntity.noContent().build();
    }
}

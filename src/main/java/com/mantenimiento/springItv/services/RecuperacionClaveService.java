package com.mantenimiento.springItv.services;

import com.mantenimiento.springItv.entities.RecuperacionClaveEntity;
import com.mantenimiento.springItv.entities.UsuarioEntity;
import com.mantenimiento.springItv.exception.ErrorApi;
import com.mantenimiento.springItv.repositories.RecuperacionClaveRepository;
import com.mantenimiento.springItv.repositories.UsuarioRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

/**
 * "He olvidado mi contraseña": manda por correo un enlace a la web para poner una nueva.
 *
 * - La respuesta es la misma exista o no una cuenta con ese email, y el correo sale en segundo
 *   plano, para que no se pueda averiguar quién está registrado.
 * - El enlace vale una hora y una sola vez; pedir otro anula los anteriores.
 * - Como mucho un correo cada 2 minutos por cuenta, para que no se pueda usar para llenar un buzón.
 * - Sin servidor de correo configurado (variables SPRING_MAIL_*), responde 503 con un mensaje claro.
 */
@Service
public class RecuperacionClaveService {

    private static final Logger log = LoggerFactory.getLogger(RecuperacionClaveService.class);

    static final Duration VALIDEZ = Duration.ofHours(1);
    static final Duration ESPERA_ENTRE_CORREOS = Duration.ofMinutes(2);

    public static final String SIN_CORREO =
            "Recuperar la contraseña por correo todavía no está disponible. Si no puedes entrar, escríbenos.";
    public static final String ENLACE_NO_VALE =
            "Este enlace ya no vale: ha caducado o ya se usó. Pide otro desde «¿Has olvidado la contraseña?».";

    private final UsuarioRepository usuarioRepository;
    private final RecuperacionClaveRepository repositorio;
    private final PasswordEncoder passwordEncoder;
    private final ObjectProvider<JavaMailSender> correo;
    private final String urlWeb;
    private final String remitente;
    private final Clock reloj;
    private final SecureRandom azar = new SecureRandom();
    private Executor enviador = Executors.newSingleThreadExecutor(r -> {
        Thread hilo = new Thread(r, "correo-recuperacion");
        hilo.setDaemon(true);
        return hilo;
    });

    public RecuperacionClaveService(UsuarioRepository usuarioRepository,
                                    RecuperacionClaveRepository repositorio,
                                    PasswordEncoder passwordEncoder,
                                    ObjectProvider<JavaMailSender> correo,
                                    @Value("${app.web-url}") String urlWeb,
                                    @Value("${app.correo.remitente:}") String remitente,
                                    ObjectProvider<Clock> reloj) {
        this.usuarioRepository = usuarioRepository;
        this.repositorio = repositorio;
        this.passwordEncoder = passwordEncoder;
        this.correo = correo;
        this.urlWeb = urlWeb.replaceAll("/+$", "");
        this.remitente = remitente;
        this.reloj = reloj.getIfAvailable(Clock::systemUTC);
    }

    /** Para los tests: enviar en el mismo hilo. */
    void setEnviador(Executor enviador) {
        this.enviador = enviador;
    }

    /** Si hay un correo configurado para mandar los enlaces. Sin él, la web y la app esconden la opción. */
    public boolean disponible() {
        return correo.getIfAvailable() != null;
    }

    @Transactional
    public void pedir(String email) {
        JavaMailSender servidor = correo.getIfAvailable();
        if (servidor == null) {
            throw new ErrorApi(HttpStatus.SERVICE_UNAVAILABLE, SIN_CORREO);
        }
        UsuarioEntity usuario = usuarioRepository.findFirstByEmailIgnoreCase(email.trim());
        if (usuario == null) {
            return;
        }
        Instant ahora = reloj.instant();
        boolean reciente = repositorio.findFirstByUsuarioIdOrderByCreadaDesc(usuario.getId())
                .map(r -> r.getCreada().plus(ESPERA_ENTRE_CORREOS).isAfter(ahora))
                .orElse(false);
        if (reciente) {
            return;
        }
        repositorio.borrarDeUsuario(usuario.getId());

        String codigo = codigoNuevo();
        RecuperacionClaveEntity r = new RecuperacionClaveEntity();
        r.setUsuario(usuario);
        r.setHuella(huella(codigo));
        r.setCreada(ahora);
        r.setCaduca(ahora.plus(VALIDEZ));
        r.setUsada(false);
        repositorio.save(r);

        SimpleMailMessage mensaje = mensaje(usuario, urlWeb + "/nueva-clave?codigo=" + codigo);
        enviador.execute(() -> {
            try {
                servidor.send(mensaje);
            } catch (RuntimeException e) {
                log.warn("No se pudo enviar el correo de recuperación: {}", e.getMessage());
            }
        });
    }

    @Transactional
    public void cambiar(String codigo, String claveNueva) {
        RecuperacionClaveEntity r = repositorio.findByHuella(huella(codigo == null ? "" : codigo.trim()))
                .filter(x -> !x.isUsada())
                .filter(x -> x.getCaduca().isAfter(reloj.instant()))
                .orElseThrow(() -> new ErrorApi(HttpStatus.BAD_REQUEST, ENLACE_NO_VALE));
        UsuarioEntity usuario = r.getUsuario();
        usuario.setPassword(passwordEncoder.encode(claveNueva));
        usuario.setClaveCambiada(reloj.instant());
        usuarioRepository.save(usuario);
        repositorio.borrarDeUsuario(usuario.getId());
    }

    private SimpleMailMessage mensaje(UsuarioEntity usuario, String enlace) {
        SimpleMailMessage m = new SimpleMailMessage();
        if (!remitente.isBlank()) {
            m.setFrom(remitente);
        }
        m.setTo(usuario.getEmail());
        m.setSubject("Cambia tu contraseña de AutoPulse");
        String saludo = usuario.getNombre() == null || usuario.getNombre().isBlank()
                ? "Hola," : "Hola, " + usuario.getNombre().trim() + ",";
        m.setText(saludo + "\n\n"
                + "Alguien (seguramente tú) ha pedido cambiar la contraseña de tu cuenta de AutoPulse ("
                + usuario.getUsername() + ").\n\n"
                + "Para poner una nueva, abre este enlace:\n" + enlace + "\n\n"
                + "Vale durante una hora y solo una vez.\n\n"
                + "Si no lo has pedido tú, no hagas nada: tu contraseña sigue siendo la misma.\n\n"
                + "AutoPulse");
        return m;
    }

    private String codigoNuevo() {
        byte[] bytes = new byte[32];
        azar.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    static String huella(String codigo) {
        try {
            byte[] h = MessageDigest.getInstance("SHA-256").digest(codigo.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : h) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}

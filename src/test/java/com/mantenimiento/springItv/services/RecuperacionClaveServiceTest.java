package com.mantenimiento.springItv.services;

import com.mantenimiento.springItv.entities.RecuperacionClaveEntity;
import com.mantenimiento.springItv.entities.UsuarioEntity;
import com.mantenimiento.springItv.exception.ErrorApi;
import com.mantenimiento.springItv.repositories.RecuperacionClaveRepository;
import com.mantenimiento.springItv.repositories.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.http.HttpStatus;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** "He olvidado mi contraseña", con la base H2 y un servidor de correo de mentira. */
@DataJpaTest
class RecuperacionClaveServiceTest {

    @Autowired
    private TestEntityManager em;

    @Autowired
    private UsuarioRepository usuarios;

    @Autowired
    private RecuperacionClaveRepository repositorio;

    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(4);
    private final JavaMailSender correo = mock(JavaMailSender.class);
    private final Reloj reloj = new Reloj(Instant.parse("2026-12-21T10:00:00Z"));
    private UsuarioEntity ana;

    @BeforeEach
    void datos() {
        ana = new UsuarioEntity();
        ana.setUsername("ana");
        ana.setNombre("Ana");
        ana.setApellidos("Prueba");
        ana.setEmail("Ana@Ejemplo.com");
        ana.setPassword(encoder.encode("vieja123"));
        em.persist(ana);
        em.flush();
    }

    private RecuperacionClaveService servicio(JavaMailSender servidor) {
        @SuppressWarnings("unchecked")
        ObjectProvider<JavaMailSender> correos = mock(ObjectProvider.class);
        when(correos.getIfAvailable()).thenReturn(servidor);
        @SuppressWarnings("unchecked")
        ObjectProvider<Clock> relojes = mock(ObjectProvider.class);
        when(relojes.getIfAvailable(any())).thenReturn(reloj);
        RecuperacionClaveService s = new RecuperacionClaveService(usuarios, repositorio, encoder, correos,
                "https://web.test/", "", relojes);
        s.setEnviador(Runnable::run);
        return s;
    }

    @Test
    void sinServidorDeCorreoAvisaConUn503() {
        ErrorApi e = assertThrows(ErrorApi.class, () -> servicio(null).pedir("ana@ejemplo.com"));
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, e.getEstado());
    }

    @Test
    void diceSiHayCorreoParaMandarLosEnlaces() {
        assertTrue(servicio(correo).disponible());
        assertFalse(servicio(null).disponible());
    }

    @Test
    void unEmailQueNoExisteNoMandaNadaNiDaError() {
        servicio(correo).pedir("nadie@ejemplo.com");
        verifyNoInteractions(correo);
        assertEquals(0, repositorio.count());
    }

    @Test
    void mandaUnEnlaceQueCambiaLaContrasenaUnaSolaVez() {
        RecuperacionClaveService s = servicio(correo);
        s.pedir("  ana@ejemplo.COM ");   // sin importar mayúsculas ni espacios

        String codigo = codigoDelCorreo();
        // En la base no queda el código, solo su huella.
        RecuperacionClaveEntity guardada = repositorio.findAll().get(0);
        assertNotEquals(codigo, guardada.getHuella());
        assertEquals(RecuperacionClaveService.huella(codigo), guardada.getHuella());

        s.cambiar(codigo, "nueva456");
        em.flush();
        em.clear();
        assertTrue(encoder.matches("nueva456", usuarios.findByUsername("ana").getPassword()));
        // Y se apunta la hora del cambio, para cerrar las sesiones que había abiertas.
        assertEquals(reloj.instant(), usuarios.findByUsername("ana").getClaveCambiada());

        ErrorApi otraVez = assertThrows(ErrorApi.class, () -> s.cambiar(codigo, "otra789"));
        assertEquals(HttpStatus.BAD_REQUEST, otraVez.getEstado());
    }

    @Test
    void elEnlaceCaducaALaHora() {
        RecuperacionClaveService s = servicio(correo);
        s.pedir("ana@ejemplo.com");
        String codigo = codigoDelCorreo();
        reloj.avanzar(Duration.ofMinutes(61));
        assertThrows(ErrorApi.class, () -> s.cambiar(codigo, "nueva456"));
    }

    @Test
    void unCodigoInventadoNoVale() {
        assertThrows(ErrorApi.class, () -> servicio(correo).cambiar("inventado", "nueva456"));
    }

    @Test
    void comoMuchoUnCorreoCadaDosMinutosYElNuevoAnulaElAnterior() {
        RecuperacionClaveService s = servicio(correo);
        s.pedir("ana@ejemplo.com");
        s.pedir("ana@ejemplo.com");
        verify(correo, times(1)).send(any(SimpleMailMessage.class));

        reloj.avanzar(Duration.ofMinutes(3));
        s.pedir("ana@ejemplo.com");
        ArgumentCaptor<SimpleMailMessage> enviados = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(correo, times(2)).send(enviados.capture());
        List<SimpleMailMessage> todos = enviados.getAllValues();
        String primero = codigo(todos.get(0));
        String segundo = codigo(todos.get(1));
        assertThrows(ErrorApi.class, () -> s.cambiar(primero, "nueva456"));
        s.cambiar(segundo, "nueva456");
    }

    @Test
    void elCorreoVaALaPersonaConElEnlaceDeLaWeb() {
        servicio(correo).pedir("ana@ejemplo.com");
        ArgumentCaptor<SimpleMailMessage> m = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(correo).send(m.capture());
        assertArrayEquals(new String[]{"Ana@Ejemplo.com"}, m.getValue().getTo());
        assertTrue(m.getValue().getText().contains("https://web.test/nueva-clave?codigo="));
        assertTrue(m.getValue().getText().startsWith("Hola, Ana,"));
    }

    private String codigoDelCorreo() {
        ArgumentCaptor<SimpleMailMessage> m = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(correo, atLeastOnce()).send(m.capture());
        return codigo(m.getValue());
    }

    private static String codigo(SimpleMailMessage m) {
        Matcher x = Pattern.compile("codigo=([A-Za-z0-9_-]+)").matcher(m.getText());
        assertTrue(x.find());
        return x.group(1);
    }

    /** Un reloj que se puede adelantar. */
    static class Reloj extends Clock {
        private Instant ahora;

        Reloj(Instant ahora) {
            this.ahora = ahora;
        }

        void avanzar(Duration d) {
            ahora = ahora.plus(d);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return ahora;
        }
    }
}

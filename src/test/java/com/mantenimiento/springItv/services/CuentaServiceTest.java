package com.mantenimiento.springItv.services;

import com.mantenimiento.springItv.dto.NotaTallerRequestDto;
import com.mantenimiento.springItv.dto.VisitaTallerDto;
import com.mantenimiento.springItv.dto.VisitaTallerRequestDto;
import com.mantenimiento.springItv.entities.CocheEntity;
import com.mantenimiento.springItv.entities.ItvEntity;
import com.mantenimiento.springItv.entities.MantenimientoEntity;
import com.mantenimiento.springItv.entities.RecambioEntity;
import com.mantenimiento.springItv.entities.RecuperacionClaveEntity;
import com.mantenimiento.springItv.entities.UsuarioEntity;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;

import java.math.BigDecimal;
import java.sql.Date;
import java.time.Instant;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

/** Borrar la cuenta se lleva todo lo suyo y nada de los demás. */
@DataJpaTest
@Import({CuentaService.class, CocheService.class, VisitaTallerService.class, MantenimientoService.class})
class CuentaServiceTest {

    @Autowired
    private TestEntityManager em;

    @Autowired
    private CuentaService cuentaService;

    @Autowired
    private VisitaTallerService visitas;

    @Test
    void borraLaCuentaConTodoLoSuyoYNoTocaLaDeOtro() {
        Long yo = usuarioConTodo("yo", "1111-AAA", "2222-BBB");
        Long otro = usuarioConTodo("otro", "3333-CCC");
        em.flush();
        em.clear();

        cuentaService.borrar(yo);
        em.flush();
        em.clear();

        assertNull(em.find(UsuarioEntity.class, yo));
        assertNull(em.find(CocheEntity.class, "1111-AAA"));
        assertNull(em.find(CocheEntity.class, "2222-BBB"));
        assertEquals(0, cuenta("SELECT COUNT(r) FROM RecambioEntity r WHERE r.usuario.id = " + yo));
        assertEquals(0, cuenta("SELECT COUNT(r) FROM RecuperacionClaveEntity r WHERE r.usuario.id = " + yo));
        assertEquals(0, cuenta("SELECT COUNT(m) FROM MantenimientoEntity m WHERE m.coche.matricula IN ('1111-AAA','2222-BBB')"));
        assertEquals(0, cuenta("SELECT COUNT(i) FROM ItvEntity i WHERE i.coche.matricula IN ('1111-AAA','2222-BBB')"));
        assertEquals(0, cuenta("SELECT COUNT(v) FROM VisitaTallerEntity v WHERE v.coche.matricula IN ('1111-AAA','2222-BBB')"));
        assertEquals(0, cuenta("SELECT COUNT(n) FROM NotaTallerEntity n WHERE n.visita.coche.matricula IN ('1111-AAA','2222-BBB')"));

        // Lo del otro usuario sigue entero.
        assertNotNull(em.find(UsuarioEntity.class, otro));
        assertNotNull(em.find(CocheEntity.class, "3333-CCC"));
        assertEquals(1, cuenta("SELECT COUNT(r) FROM RecambioEntity r WHERE r.usuario.id = " + otro));
        assertEquals(1, cuenta("SELECT COUNT(r) FROM RecuperacionClaveEntity r WHERE r.usuario.id = " + otro));
        assertEquals(1, cuenta("SELECT COUNT(m) FROM MantenimientoEntity m WHERE m.coche.matricula = '3333-CCC'"));
        assertEquals(1, cuenta("SELECT COUNT(v) FROM VisitaTallerEntity v WHERE v.coche.matricula = '3333-CCC'"));
    }

    @Test
    void unaCuentaSinNadaTambienSeBorra() {
        UsuarioEntity u = usuario("vacio");
        em.flush();
        em.clear();
        cuentaService.borrar(u.getId());
        em.flush();
        em.clear();
        assertNull(em.find(UsuarioEntity.class, u.getId()));
    }

    private long cuenta(String jpql) {
        return em.getEntityManager().createQuery(jpql, Long.class).getSingleResult();
    }

    private Long usuarioConTodo(String nombre, String... matriculas) {
        UsuarioEntity u = usuario(nombre);
        for (String m : matriculas) {
            CocheEntity c = new CocheEntity();
            c.setMatricula(m);
            c.setMarca("Marca");
            c.setModelo("Modelo");
            c.setAno(2010);
            c.setKilometros(100_000);
            c.setUsuario(u);
            em.persist(c);

            ItvEntity itv = new ItvEntity();
            itv.setCoche(c);
            itv.setFechaApto(Date.valueOf(LocalDate.of(2025, 1, 1)));
            itv.setFechaProximaItv(LocalDate.of(2026, 1, 1));
            em.persist(itv);

            MantenimientoEntity mant = new MantenimientoEntity();
            mant.setCoche(c);
            mant.setDescripcion("Aceite");
            mant.setPrecio(80);
            mant.setFecha(Date.valueOf(LocalDate.of(2025, 3, 1)));
            mant.setKmMantenimiento(95_000);
            em.persist(mant);
        }
        RecambioEntity r = new RecambioEntity();
        r.setUsuario(u);
        r.setDescripcion("Escobillas");
        r.setPrecio(new BigDecimal("12.50"));
        em.persist(r);

        RecuperacionClaveEntity rc = new RecuperacionClaveEntity();
        rc.setUsuario(u);
        rc.setHuella(RecuperacionClaveService.huella("codigo-" + nombre));
        rc.setCreada(Instant.now());
        rc.setCaduca(Instant.now().plusSeconds(3600));
        em.persist(rc);
        em.flush();

        VisitaTallerRequestDto v = new VisitaTallerRequestDto();
        v.setTaller("Taller Pepe");
        v.setFechaEntrada("2026-12-14");
        v.setMotivo("Ruido");
        VisitaTallerDto abierta = visitas.abrir(matriculas[0], u.getId(), v);
        NotaTallerRequestDto nota = new NotaTallerRequestDto();
        nota.setTexto("Es el embrague");
        visitas.anadirNota(abierta.getIdVisita(), u.getId(), nota);
        return u.getId();
    }

    private UsuarioEntity usuario(String nombre) {
        UsuarioEntity u = new UsuarioEntity();
        u.setUsername(nombre);
        u.setNombre(nombre);
        u.setApellidos("Prueba");
        u.setPassword("x");
        u.setEmail(nombre + "@example.com");
        return em.persist(u);
    }
}

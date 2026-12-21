package com.mantenimiento.springItv.services;

import com.mantenimiento.springItv.dto.AlertaVehiculoDto;
import com.mantenimiento.springItv.dto.PlanTareaDto;
import com.mantenimiento.springItv.dto.PlanTareaRequestDto;
import com.mantenimiento.springItv.entities.CocheEntity;
import com.mantenimiento.springItv.entities.MantenimientoEntity;
import com.mantenimiento.springItv.entities.UsuarioEntity;
import com.mantenimiento.springItv.exception.ErrorApi;
import com.mantenimiento.springItv.repositories.PlanTareaRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;

import java.sql.Date;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** El plan de un coche con la base: lo recomendado, lo que cambia la persona y sus avisos. */
@DataJpaTest
@Import({PlanService.class, MantenimientoService.class, NeumaticoService.class})
class PlanServiceTest {

    private static final LocalDate HOY = LocalDate.of(2026, 12, 21);

    @Autowired
    private TestEntityManager em;

    @Autowired
    private PlanService planService;

    @Autowired
    private PlanTareaRepository repositorio;

    private CocheEntity coche;

    @BeforeEach
    void datos() {
        UsuarioEntity u = new UsuarioEntity();
        u.setUsername("plan");
        u.setNombre("Plan");
        u.setApellidos("Prueba");
        u.setPassword("x");
        u.setEmail("plan@ejemplo.test");
        em.persist(u);
        coche = new CocheEntity();
        coche.setMatricula("2096-HXK");
        coche.setMarca("Dacia");
        coche.setModelo("Sandero");
        coche.setAno(2018);
        coche.setKilometros(98_800);
        coche.setUsuario(u);
        em.persist(coche);
        MantenimientoEntity aceite = new MantenimientoEntity();
        aceite.setCoche(coche);
        aceite.setDescripcion("Cambio de aceite y filtro");
        aceite.setFecha(Date.valueOf(HOY.minusMonths(3)));
        aceite.setKmMantenimiento(80_000);
        em.persist(aceite);
        MantenimientoEntity liquido = new MantenimientoEntity();
        liquido.setCoche(coche);
        liquido.setDescripcion("Líquido de frenos");
        liquido.setFecha(Date.valueOf(LocalDate.of(2023, 1, 15)));
        liquido.setKmMantenimiento(60_000);
        em.persist(liquido);
        em.flush();
    }

    private PlanTareaDto tarea(List<PlanTareaDto> plan, String clave) {
        return plan.stream().filter(t -> t.getClave().equals(clave)).findFirst().orElseThrow();
    }

    @Test
    void sinCambiarNadaUsaLoRecomendadoYNoGuardaNada() {
        List<PlanTareaDto> plan = planService.plan(coche, HOY);
        assertEquals(PlanMantenimiento.TAREAS.size(), plan.size());
        PlanTareaDto aceite = tarea(plan, "ACEITE_MOTOR");
        assertEquals(20_000, aceite.getCadaKm());
        assertEquals(1_200, aceite.getKmRestantes());
        assertEquals("warning", aceite.getUrgencia());
        assertFalse(aceite.isCambiada());
        assertNull(tarea(plan, "BATERIA").getUrgencia());   // sin datos
        assertEquals(0, repositorio.count());
    }

    @Test
    void cambiarCadaCuantoYApuntarLaUltimaVez() {
        PlanTareaRequestDto datos = new PlanTareaRequestDto();
        datos.setCadaKm(15_000);
        datos.setCadaMeses(12);
        PlanTareaDto aceite = planService.guardar(coche, "ACEITE_MOTOR", datos, HOY);
        assertEquals(-3_800, aceite.getKmRestantes());
        assertEquals("danger", aceite.getUrgencia());
        assertTrue(aceite.isCambiada());

        PlanTareaRequestDto bateria = new PlanTareaRequestDto();
        bateria.setCadaMeses(48);
        bateria.setUltimaFecha(LocalDate.of(2024, 3, 1));
        PlanTareaDto b = planService.guardar(coche, "BATERIA", bateria, HOY);
        assertEquals("2028-03-01", b.getFechaObjetivo());
        assertEquals("manual", b.getUltimaDesde());
        assertEquals("2024-03-01", b.getManualFecha());
        assertFalse(b.isCambiada());

        // Guardar otra vez la misma tarea la cambia, no crea otra fila.
        bateria.setCadaMeses(60);
        planService.guardar(coche, "BATERIA", bateria, HOY);
        assertEquals(2, repositorio.count());
    }

    @Test
    void unaTareaApagadaNoAvisa() {
        PlanTareaRequestDto datos = new PlanTareaRequestDto();
        datos.setActiva(false);
        PlanTareaDto t = planService.guardar(coche, "LIQUIDO_FRENOS", datos, HOY);
        assertFalse(t.isActiva());
        assertNull(t.getUrgencia());
        assertTrue(planService.alertas(coche, HOY).stream().noneMatch(a -> "LIQUIDO_FRENOS".equals(a.getClave())));
    }

    @Test
    void losAvisosDelPlanLlevanSuClave() {
        List<AlertaVehiculoDto> avisos = planService.alertas(coche, HOY);
        AlertaVehiculoDto aceite = avisos.stream().filter(a -> "ACEITE_MOTOR".equals(a.getClave())).findFirst().orElseThrow();
        assertEquals("ACEITE_MOTOR", aceite.getTipo());
        assertEquals("km", aceite.getVence());
        AlertaVehiculoDto liquido = avisos.stream().filter(a -> "LIQUIDO_FRENOS".equals(a.getClave())).findFirst().orElseThrow();
        assertEquals("PLAN", liquido.getTipo());
        assertEquals("Líquido de frenos", liquido.getTitulo());
        assertEquals("fecha", liquido.getVence());
        assertEquals("danger", liquido.getUrgencia());
        assertEquals(2, avisos.size());   // el resto, sin datos
    }

    @Test
    void loQueNoValeSeExplica() {
        PlanTareaRequestDto nada = new PlanTareaRequestDto();
        ErrorApi e = assertThrows(ErrorApi.class, () -> planService.guardar(coche, "FILTROS", nada, HOY));
        assertTrue(e.getMessage().startsWith("Pon cada cuántos km"));

        PlanTareaRequestDto demasiados = new PlanTareaRequestDto();
        demasiados.setCadaKm(30_000);
        demasiados.setUltimoKm(120_000);
        e = assertThrows(ErrorApi.class, () -> planService.guardar(coche, "FILTROS", demasiados, HOY));
        assertTrue(e.getMessage().contains("98.800"), e.getMessage());

        assertThrows(ErrorApi.class, () -> planService.guardar(coche, "INVENTADA", demasiados, HOY));
    }
}

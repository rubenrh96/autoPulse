package com.mantenimiento.springItv.services;

import com.mantenimiento.springItv.entities.CategoriaEntity;
import com.mantenimiento.springItv.entities.MantenimientoEntity;
import com.mantenimiento.springItv.entities.NeumaticoEntity;
import org.junit.jupiter.api.Test;

import java.sql.Date;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** El plan de mantenimiento: qué registro cuenta para cada tarea y cuándo toca la siguiente. */
class PlanMantenimientoTest {

    private static final LocalDate HOY = LocalDate.of(2026, 12, 21);

    private static MantenimientoEntity mant(String descripcion, String categoria, LocalDate fecha, int km) {
        MantenimientoEntity m = new MantenimientoEntity();
        m.setDescripcion(descripcion);
        if (categoria != null) {
            CategoriaEntity c = new CategoriaEntity();
            c.setDescripcion(categoria);
            m.setCategoria(c);
        }
        m.setFecha(Date.valueOf(fecha));
        m.setKmMantenimiento(km);
        return m;
    }

    private static PlanMantenimiento.Tarea tarea(String clave) {
        return PlanMantenimiento.tarea(clave).orElseThrow();
    }

    private static List<String> tareasDe(MantenimientoEntity m) {
        return PlanMantenimiento.TAREAS.stream()
                .filter(t -> !PlanMantenimiento.hechosDe(t, List.of(m), List.of()).isEmpty())
                .map(PlanMantenimiento.Tarea::clave)
                .toList();
    }

    @Test
    void cadaRegistroCuentaParaSuTarea() {
        LocalDate f = LocalDate.of(2025, 3, 1);
        assertEquals(List.of("ACEITE_MOTOR"), tareasDe(mant("Cambio de aceite", "Cambio aceite/filtro del motor", f, 1)));
        assertEquals(List.of("ACEITE_CAJA"), tareasDe(mant("Aceite caja automática", null, f, 1)));
        assertEquals(List.of("FILTROS"), tareasDe(mant("Cambio", "Filtros (aire, habitáculo, combustible)", f, 1)));
        assertEquals(List.of("FILTROS"), tareasDe(mant("Filtro de aire y de habitáculo", null, f, 1)));
        assertEquals(List.of("FRENOS"), tareasDe(mant("Pastillas delanteras", null, f, 1)));
        assertEquals(List.of("LIQUIDO_FRENOS"), tareasDe(mant("Cambio de líquido de frenos", null, f, 1)));
        assertEquals(List.of("FRENOS", "LIQUIDO_FRENOS"), tareasDe(mant("Discos, pastillas y líquido de frenos", null, f, 1)));
        assertEquals(List.of("DISTRIBUCION"), tareasDe(mant("Kit de distribución", null, f, 1)));
        assertEquals(List.of("BATERIA"), tareasDe(mant("Batería nueva", null, f, 1)));
        assertEquals(List.of("ANTICONGELANTE"), tareasDe(mant("Rellenar refrigerante", null, f, 1)));
        assertEquals(List.of("NEUMATICOS"), tareasDe(mant("4 neumáticos", "Cambio neumáticos", f, 1)));
        // El filtro del cambio de aceite no es «filtros de aire y habitáculo».
        assertEquals(List.of("ACEITE_MOTOR"), tareasDe(mant("Aceite y filtro de aceite", null, f, 1)));
        assertEquals(List.of(), tareasDe(mant("Lavado", "Otros", f, 1)));
    }

    @Test
    void losNeumaticosApuntadosTambienCuentan() {
        NeumaticoEntity n = new NeumaticoEntity();
        n.setMarca("Michelin");
        n.setModelo("Primacy 4");
        n.setFechaMontaje(Date.valueOf(LocalDate.of(2024, 5, 10)));
        n.setKmMontaje(80_000);
        List<PlanMantenimiento.Hecho> hechos = PlanMantenimiento.hechosDe(tarea("NEUMATICOS"), List.of(), List.of(n));
        assertEquals(1, hechos.size());
        assertEquals(80_000, hechos.get(0).km());
        assertEquals("Neumáticos Michelin Primacy 4", hechos.get(0).descripcion());
    }

    @Test
    void sinNingunaVezNoHayDatos() {
        PlanMantenimiento.Estado e = PlanMantenimiento.calcular(20_000, 12, List.of(), null, null, 90_000, HOY);
        assertFalse(e.conDatos());
        assertNull(e.kmObjetivo());
        assertNull(e.fechaObjetivo());
    }

    @Test
    void tocaLoQueLlegueAntesKmOFecha() {
        // Aceite hace 3 meses a los 80.000; el coche lleva 98.800: por km toca ya (quedan 1.200).
        List<PlanMantenimiento.Hecho> hechos = List.of(new PlanMantenimiento.Hecho(HOY.minusMonths(3), 80_000, "Aceite"));
        PlanMantenimiento.Estado e = PlanMantenimiento.calcular(20_000, 12, hechos, null, null, 98_800, HOY);
        assertEquals(100_000, e.kmObjetivo());
        assertEquals(1_200, e.kmRestantes());
        assertEquals(HOY.plusMonths(9), e.fechaObjetivo());
        assertEquals("km", e.vence());
        assertEquals(AlertasCalculator.WARNING, e.urgencia());
        assertEquals("registro", e.ultimaDesde());
        assertEquals("Aceite", e.ultimaDescripcion());

        // Con pocos km pero hace casi un año: toca por fecha.
        hechos = List.of(new PlanMantenimiento.Hecho(HOY.minusMonths(12).plusDays(3), 80_000, "Aceite"));
        e = PlanMantenimiento.calcular(20_000, 12, hechos, null, null, 85_000, HOY);
        assertEquals("fecha", e.vence());
        assertEquals(3, e.diasRestantes());
        assertEquals(AlertasCalculator.DANGER, e.urgencia());
    }

    @Test
    void lasTareasSoloPorTiempoNoMiranLosKm() {
        List<PlanMantenimiento.Hecho> hechos = List.of(new PlanMantenimiento.Hecho(LocalDate.of(2023, 1, 15), 50_000, "Líquido"));
        PlanMantenimiento.Estado e = PlanMantenimiento.calcular(null, 24, hechos, null, null, 90_000, HOY);
        assertNull(e.kmObjetivo());
        assertEquals(LocalDate.of(2025, 1, 15), e.fechaObjetivo());
        assertTrue(e.diasRestantes() < 0);
        assertEquals("fecha", e.vence());
        assertEquals(AlertasCalculator.DANGER, e.urgencia());
    }

    @Test
    void laUltimaVezApuntadaAManoCuentaSiEsMasNueva() {
        List<PlanMantenimiento.Hecho> hechos = List.of(new PlanMantenimiento.Hecho(LocalDate.of(2020, 6, 1), 60_000, "Batería"));
        PlanMantenimiento.Estado e = PlanMantenimiento.calcular(null, 48, hechos, null, LocalDate.of(2025, 2, 1), 90_000, HOY);
        assertEquals(LocalDate.of(2025, 2, 1), e.ultimaFecha());
        assertEquals("manual", e.ultimaDesde());
        assertNull(e.ultimaDescripcion());
        assertEquals(LocalDate.of(2029, 2, 1), e.fechaObjetivo());
        assertEquals(AlertasCalculator.OK, e.urgencia());

        // Si el registro es más nuevo que lo apuntado a mano, manda el registro.
        e = PlanMantenimiento.calcular(null, 48, hechos, null, LocalDate.of(2019, 1, 1), 90_000, HOY);
        assertEquals("registro", e.ultimaDesde());
        assertEquals(LocalDate.of(2020, 6, 1), e.ultimaFecha());
    }

    @Test
    void soloConLosKmApuntadosAManoTambienCalcula() {
        PlanMantenimiento.Estado e = PlanMantenimiento.calcular(120_000, 72, List.of(), 70_000, null, 90_000, HOY);
        assertEquals(190_000, e.kmObjetivo());
        assertEquals(100_000, e.kmRestantes());
        assertNull(e.fechaObjetivo());
        assertEquals("km", e.vence());
        assertEquals("manual", e.ultimaDesde());
    }
}

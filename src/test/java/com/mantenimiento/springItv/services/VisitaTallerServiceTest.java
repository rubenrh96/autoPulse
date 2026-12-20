package com.mantenimiento.springItv.services;

import com.mantenimiento.springItv.dto.NotaTallerRequestDto;
import com.mantenimiento.springItv.dto.RecogerVisitaRequestDto;
import com.mantenimiento.springItv.dto.VisitaTallerDto;
import com.mantenimiento.springItv.dto.VisitaTallerRequestDto;
import com.mantenimiento.springItv.entities.CategoriaEntity;
import com.mantenimiento.springItv.entities.CocheEntity;
import com.mantenimiento.springItv.entities.MantenimientoEntity;
import com.mantenimiento.springItv.entities.UsuarioEntity;
import com.mantenimiento.springItv.exception.ErrorApi;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;

import java.text.SimpleDateFormat;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Visitas al taller contra una base H2 de verdad: abrir, apuntar novedades, recoger en varias
 * líneas (cada una un mantenimiento), y que nadie toque las visitas de otro.
 */
@DataJpaTest
@Import({VisitaTallerService.class, MantenimientoService.class, CocheService.class})
class VisitaTallerServiceTest {

    @Autowired
    private TestEntityManager em;

    @Autowired
    private VisitaTallerService servicio;

    @Autowired
    private CocheService cocheService;

    private Long yo;
    private Long otro;
    private Long aceite;
    private Long frenos;

    @BeforeEach
    void datos() {
        yo = usuario("yo").getId();
        otro = usuario("otro").getId();
        coche("1111-AAA", 100_000, yo);
        coche("2222-BBB", 50_000, otro);
        aceite = categoria("Cambio aceite/filtro del motor");
        frenos = categoria("Frenos");
        em.flush();
        em.clear();
    }

    @Test
    void recogerEnVariasLineasCreaUnMantenimientoPorLineaYCierraLaVisita() {
        VisitaTallerDto v = servicio.abrir("1111-AAA", yo, visita("2026-12-14", 100_200, "Ruido al frenar"));
        assertEquals("EN_TALLER", v.getEstado());
        assertEquals(100_200, v.getKmEntrada());

        VisitaTallerDto recogida = servicio.recoger(v.getIdVisita(), yo, recogida("2026-12-18", 100_230,
                trabajo("Cambio de aceite y filtro", 120.5, aceite),
                trabajo("Pastillas delanteras", 89.99, frenos)));

        assertEquals("RECOGIDO", recogida.getEstado());
        assertEquals("2026-12-18", recogida.getFechaSalida());
        assertEquals(210.49, recogida.getImporteFinal(), 0.001);
        assertEquals(2, recogida.getTrabajos().size());

        em.flush();
        em.clear();
        List<MantenimientoEntity> mants = em.getEntityManager()
                .createQuery("SELECT m FROM MantenimientoEntity m WHERE m.coche.matricula = '1111-AAA' ORDER BY m.idFactura",
                        MantenimientoEntity.class).getResultList();
        assertEquals(2, mants.size());
        MantenimientoEntity primero = mants.get(0);
        assertEquals("Cambio de aceite y filtro", primero.getDescripcion());
        assertEquals("Cambio aceite/filtro del motor", primero.getCategoria().getDescripcion());
        assertEquals(100_230, primero.getKmMantenimiento());
        assertEquals("2026-12-18", new SimpleDateFormat("yyyy-MM-dd").format(primero.getFecha()));
        assertTrue(primero.isPagado());
        assertEquals("Frenos", mants.get(1).getCategoria().getDescripcion());
        // Los km del coche suben con los de la recogida.
        assertEquals(100_230, em.find(CocheEntity.class, "1111-AAA").getKilometros());
    }

    @Test
    void soloUnaVisitaAbiertaPorCoche() {
        VisitaTallerDto v = servicio.abrir("1111-AAA", yo, visita("2026-12-14", null, "Revisión"));
        assertError(HttpStatus.CONFLICT, () -> servicio.abrir("1111-AAA", yo, visita("2026-12-15", null, "Otra")));

        servicio.recoger(v.getIdVisita(), yo, recogida("2026-12-15", null, trabajo("Revisión", 60, frenos)));
        // Ya recogido: se puede volver a llevar.
        assertNotNull(servicio.abrir("1111-AAA", yo, visita("2026-12-20", null, "Otra vez")).getIdVisita());
    }

    @Test
    void sinKmDeEntradaTomaLosDelCoche() {
        VisitaTallerDto v = servicio.abrir("1111-AAA", yo, visita("2026-12-14", null, "Revisión"));
        assertEquals(100_000, v.getKmEntrada());
    }

    @Test
    void unaNovedadConImporteCambiaElPresupuesto() {
        VisitaTallerRequestDto datos = visita("2026-12-14", null, "Ruido");
        datos.setPresupuesto(150.0);
        VisitaTallerDto v = servicio.abrir("1111-AAA", yo, datos);

        servicio.anadirNota(v.getIdVisita(), yo, nota("Hay que cambiar también el manguito", null));
        VisitaTallerDto conImporte = servicio.anadirNota(v.getIdVisita(), yo, nota("Nuevo precio con el manguito", 230.0));

        assertEquals(230.0, conImporte.getPresupuesto());
        assertEquals(2, conImporte.getNotas().size());
        assertNotNull(conImporte.getNotas().get(0).getIdNota());
        assertEquals("Hay que cambiar también el manguito", conImporte.getNotas().get(0).getTexto());

        VisitaTallerDto sinPrimera = servicio.borrarNota(v.getIdVisita(), conImporte.getNotas().get(0).getIdNota(), yo);
        assertEquals(1, sinPrimera.getNotas().size());
        assertEquals("Nuevo precio con el manguito", sinPrimera.getNotas().get(0).getTexto());
    }

    @Test
    void unaVisitaCerradaNoAdmiteCambios() {
        VisitaTallerDto v = servicio.abrir("1111-AAA", yo, visita("2026-12-14", null, "Revisión"));
        servicio.recoger(v.getIdVisita(), yo, recogida("2026-12-15", null, trabajo("Revisión", 60, frenos)));

        assertError(HttpStatus.CONFLICT, () -> servicio.anadirNota(v.getIdVisita(), yo, nota("Tarde", null)));
        assertError(HttpStatus.CONFLICT, () -> servicio.recoger(v.getIdVisita(), yo,
                recogida("2026-12-16", null, trabajo("Otra vez", 1, frenos))));
        assertError(HttpStatus.CONFLICT, () -> servicio.actualizar(v.getIdVisita(), yo, visita("2026-12-14", null, "x")));
    }

    @Test
    void recogerConDatosQueNoCuadranNoGuardaNada() {
        VisitaTallerDto v = servicio.abrir("1111-AAA", yo, visita("2026-12-14", 100_200, "Revisión"));

        assertError(HttpStatus.BAD_REQUEST, () -> servicio.recoger(v.getIdVisita(), yo,
                recogida("2026-12-13", null, trabajo("Antes de dejarlo", 10, frenos))));
        assertError(HttpStatus.BAD_REQUEST, () -> servicio.recoger(v.getIdVisita(), yo,
                recogida("2026-12-15", 100_100, trabajo("Menos km", 10, frenos))));
        // Un tipo que no existe: no se guarda ninguna línea, tampoco la buena.
        assertError(HttpStatus.BAD_REQUEST, () -> servicio.recoger(v.getIdVisita(), yo,
                recogida("2026-12-15", null, trabajo("Bien", 10, frenos), trabajo("Mal", 10, 999_999L))));

        em.flush();
        assertEquals(0L, em.getEntityManager()
                .createQuery("SELECT COUNT(m) FROM MantenimientoEntity m", Long.class).getSingleResult());
        assertEquals("EN_TALLER", servicio.obtener(v.getIdVisita(), yo).getEstado());
    }

    @Test
    void elDiaPrevistoNoPuedeSerAntesDeDejarlo() {
        VisitaTallerRequestDto datos = visita("2026-12-14", null, "Revisión");
        datos.setFechaPrevista("2026-12-10");
        assertError(HttpStatus.BAD_REQUEST, () -> servicio.abrir("1111-AAA", yo, datos));
    }

    @Test
    void nadieVeNiTocaLasVisitasDeOtro() {
        VisitaTallerDto mia = servicio.abrir("1111-AAA", yo, visita("2026-12-14", null, "Revisión"));
        servicio.abrir("2222-BBB", otro, visita("2026-12-14", null, "La suya"));

        assertError(HttpStatus.NOT_FOUND, () -> servicio.obtener(mia.getIdVisita(), otro));
        assertError(HttpStatus.NOT_FOUND, () -> servicio.anadirNota(mia.getIdVisita(), otro, nota("Hola", null)));
        assertError(HttpStatus.NOT_FOUND, () -> servicio.borrar(mia.getIdVisita(), otro));
        assertError(HttpStatus.NOT_FOUND, () -> servicio.abrir("1111-AAA", otro, visita("2026-12-14", null, "x")));
        assertError(HttpStatus.NOT_FOUND, () -> servicio.listarDeCoche("1111-AAA", otro));

        List<VisitaTallerDto> abiertas = servicio.abiertasDeUsuario(yo);
        assertEquals(1, abiertas.size());
        assertEquals("1111-AAA", abiertas.get(0).getMatricula());
    }

    @Test
    void borrarLaVisitaNoBorraLosMantenimientos() {
        VisitaTallerDto v = servicio.abrir("1111-AAA", yo, visita("2026-12-14", null, "Revisión"));
        servicio.anadirNota(v.getIdVisita(), yo, nota("Listo mañana", null));
        servicio.recoger(v.getIdVisita(), yo, recogida("2026-12-15", null, trabajo("Revisión", 60, frenos)));

        servicio.borrar(v.getIdVisita(), yo);
        em.flush();
        em.clear();

        assertTrue(servicio.listarDeCoche("1111-AAA", yo).isEmpty());
        assertEquals(1L, em.getEntityManager()
                .createQuery("SELECT COUNT(m) FROM MantenimientoEntity m", Long.class).getSingleResult());
    }

    @Test
    void borrarElCocheBorraSusVisitas() {
        VisitaTallerDto v = servicio.abrir("1111-AAA", yo, visita("2026-12-14", null, "Revisión"));
        servicio.anadirNota(v.getIdVisita(), yo, nota("Listo mañana", null));
        servicio.recoger(v.getIdVisita(), yo, recogida("2026-12-15", null, trabajo("Revisión", 60, frenos)));
        servicio.abrir("1111-AAA", yo, visita("2026-12-20", null, "Otra"));
        em.flush();
        em.clear();

        cocheService.eliminarCoche("1111-AAA");
        em.flush();
        em.clear();

        assertNull(em.find(CocheEntity.class, "1111-AAA"));
        assertEquals(0L, em.getEntityManager()
                .createQuery("SELECT COUNT(v) FROM VisitaTallerEntity v", Long.class).getSingleResult());
        assertEquals(0L, em.getEntityManager()
                .createQuery("SELECT COUNT(n) FROM NotaTallerEntity n", Long.class).getSingleResult());
    }

    // ---- Ayudas ----

    private UsuarioEntity usuario(String nombre) {
        UsuarioEntity u = new UsuarioEntity();
        u.setUsername(nombre);
        u.setNombre(nombre);
        u.setApellidos("Prueba");
        u.setPassword("x");
        u.setEmail(nombre + "@example.com");
        return em.persist(u);
    }

    private void coche(String matricula, int km, Long usuarioId) {
        CocheEntity c = new CocheEntity();
        c.setMatricula(matricula);
        c.setMarca("Marca");
        c.setModelo("Modelo " + matricula);
        c.setAno(2010);
        c.setKilometros(km);
        c.setUsuario(em.find(UsuarioEntity.class, usuarioId));
        em.persist(c);
    }

    private Long categoria(String descripcion) {
        CategoriaEntity c = new CategoriaEntity();
        c.setDescripcion(descripcion);
        c.setTipoCategoria(1);
        return em.persist(c).getIdCategoria();
    }

    private static VisitaTallerRequestDto visita(String entrada, Integer km, String motivo) {
        VisitaTallerRequestDto d = new VisitaTallerRequestDto();
        d.setTaller("Taller Pepe");
        d.setFechaEntrada(entrada);
        d.setKmEntrada(km);
        d.setMotivo(motivo);
        return d;
    }

    private static NotaTallerRequestDto nota(String texto, Double importe) {
        NotaTallerRequestDto n = new NotaTallerRequestDto();
        n.setTexto(texto);
        n.setImporte(importe);
        return n;
    }

    private static RecogerVisitaRequestDto.Trabajo trabajo(String descripcion, double precio, Long categoria) {
        RecogerVisitaRequestDto.Trabajo t = new RecogerVisitaRequestDto.Trabajo();
        t.setDescripcion(descripcion);
        t.setPrecio(precio);
        t.setIdCategoria(categoria);
        return t;
    }

    private static RecogerVisitaRequestDto recogida(String salida, Integer km, RecogerVisitaRequestDto.Trabajo... trabajos) {
        RecogerVisitaRequestDto r = new RecogerVisitaRequestDto();
        r.setFechaSalida(salida);
        r.setKm(km);
        r.setTrabajos(List.of(trabajos));
        return r;
    }

    private static void assertError(HttpStatus esperado, org.junit.jupiter.api.function.Executable accion) {
        ErrorApi e = assertThrows(ErrorApi.class, accion);
        assertEquals(esperado, e.getEstado(), e.getMessage());
    }
}

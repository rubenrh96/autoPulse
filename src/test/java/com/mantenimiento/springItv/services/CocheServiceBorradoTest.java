package com.mantenimiento.springItv.services;

import com.mantenimiento.springItv.entities.CocheEntity;
import com.mantenimiento.springItv.entities.ItvEntity;
import com.mantenimiento.springItv.entities.PlanTareaEntity;
import com.mantenimiento.springItv.entities.RepostajeEntity;
import com.mantenimiento.springItv.entities.UsuarioEntity;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;

import java.sql.Date;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Borrar un coche tiene que borrarlo de verdad. Con deleteById() la API respondía 204 pero el
 * coche seguía en la base: el usuario lo tenía en su colección EAGER con cascade ALL y el
 * flush lo volvía a persistir.
 */
@DataJpaTest
@Import(CocheService.class)
class CocheServiceBorradoTest {

    @Autowired
    private TestEntityManager em;

    @Autowired
    private CocheService cocheService;

    private UsuarioEntity usuario;

    private void crearDatos() {
        usuario = new UsuarioEntity();
        usuario.setUsername("prueba");
        usuario.setNombre("Prueba");
        usuario.setApellidos("Borrado");
        usuario.setPassword("x");
        usuario.setEmail("prueba@example.com");
        em.persist(usuario);

        for (String matricula : new String[]{"1111-AAA", "2222-BBB"}) {
            CocheEntity coche = new CocheEntity();
            coche.setMatricula(matricula);
            coche.setMarca("Marca");
            coche.setModelo("Modelo");
            coche.setAno(2010);
            coche.setKilometros(100_000);
            coche.setUsuario(usuario);
            em.persist(coche);

            ItvEntity itv = new ItvEntity();
            itv.setCoche(coche);
            itv.setFechaApto(Date.valueOf(LocalDate.of(2025, 1, 1)));
            itv.setFechaProximaItv(LocalDate.of(2026, 1, 1));
            em.persist(itv);

            RepostajeEntity repostaje = new RepostajeEntity();
            repostaje.setCoche(coche);
            repostaje.setPrecio(50);
            repostaje.setLitros(30);
            repostaje.setFecha(Date.valueOf(LocalDate.of(2025, 2, 1)));
            em.persist(repostaje);

            PlanTareaEntity tarea = new PlanTareaEntity();
            tarea.setCoche(coche);
            tarea.setClave("LIQUIDO_FRENOS");
            tarea.setActiva(true);
            tarea.setCadaMeses(36);
            em.persist(tarea);
        }
        em.flush();
        em.clear();
    }

    private long contar(String jpql, String matricula) {
        return em.getEntityManager().createQuery(jpql, Long.class)
                .setParameter("m", matricula).getSingleResult();
    }

    @Test
    void borraElCocheYSusRegistrosAunqueElUsuarioTengaSusCochesCargados() {
        crearDatos();
        // Como en la API: el usuario autenticado está cargado, y con él (EAGER) sus coches.
        UsuarioEntity cargado = em.find(UsuarioEntity.class, usuario.getId());
        assertEquals(2, cargado.getCoches().size());

        cocheService.eliminarCoche("1111-AAA");
        em.flush();
        em.clear();

        assertNull(em.find(CocheEntity.class, "1111-AAA"));
        assertEquals(0, contar("SELECT COUNT(x) FROM ItvEntity x WHERE x.coche.matricula = :m", "1111-AAA"));
        assertEquals(0, contar("SELECT COUNT(x) FROM RepostajeEntity x WHERE x.coche.matricula = :m", "1111-AAA"));
        assertEquals(0, contar("SELECT COUNT(x) FROM PlanTareaEntity x WHERE x.coche.matricula = :m", "1111-AAA"));
        assertEquals(1, contar("SELECT COUNT(x) FROM PlanTareaEntity x WHERE x.coche.matricula = :m", "2222-BBB"));

        // El otro coche del usuario y sus registros no se tocan.
        assertNotNull(em.find(CocheEntity.class, "2222-BBB"));
        assertEquals(1, contar("SELECT COUNT(x) FROM ItvEntity x WHERE x.coche.matricula = :m", "2222-BBB"));
        assertEquals(1, contar("SELECT COUNT(x) FROM RepostajeEntity x WHERE x.coche.matricula = :m", "2222-BBB"));
    }
}

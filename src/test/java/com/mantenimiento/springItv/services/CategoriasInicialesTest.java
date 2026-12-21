package com.mantenimiento.springItv.services;

import com.mantenimiento.springItv.entities.CategoriaEntity;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.jdbc.core.JdbcTemplate;

import javax.sql.DataSource;
import java.util.HashSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Las categorías que faltan se añaden una vez, sin tocar las que ya hay. */
@DataJpaTest
class CategoriasInicialesTest {

    @Autowired
    private TestEntityManager em;

    @Autowired
    private DataSource dataSource;

    private CategoriasIniciales categorias;

    @BeforeEach
    void preparar() {
        categorias = new CategoriasIniciales(new JdbcTemplate(dataSource));
    }

    @Test
    void anadeSoloLasQueFaltanYRespetaLasExistentes() {
        // Como en la base real: números puestos a mano y con huecos.
        insertar(5, 1, "Cambio luneta");
        insertar(12, 1, "revision  general");   // ya está, escrita de otra forma
        insertar(7, 2, "Batería");
        em.flush();

        int nuevas = categorias.completar();

        assertEquals(CategoriasIniciales.DE_MANTENIMIENTO.size() - 1 + CategoriasIniciales.DE_RECAMBIO.size(), nuevas);
        List<CategoriaEntity> todas = todas();
        assertEquals(3 + nuevas, todas.size());
        // Las de antes, intactas.
        assertEquals("Cambio luneta", em.find(CategoriaEntity.class, 5L).getDescripcion());
        assertEquals("revision  general", em.find(CategoriaEntity.class, 12L).getDescripcion());
        // Números nuevos sin repetir y por encima del más alto que había.
        assertEquals(todas.size(), new HashSet<>(todas.stream().map(CategoriaEntity::getIdCategoria).toList()).size());
        assertTrue(todas.stream().filter(c -> c.getIdCategoria() > 12).count() == nuevas);
        // "Batería" de mantenimiento es distinta de "Batería" de recambio.
        assertEquals(2, todas.stream().filter(c -> "Batería".equals(c.getDescripcion())).count());
        assertTrue(todas.stream().anyMatch(c -> c.getTipoCategoria() == 2 && "AdBlue".equals(c.getDescripcion())));

        assertEquals(0, categorias.completar(), "La segunda vez no añade nada");
        assertEquals(3 + nuevas, todas().size());
    }

    @Test
    void conLaTablaVaciaLasAnadeTodas() {
        int nuevas = categorias.completar();
        assertEquals(CategoriasIniciales.DE_MANTENIMIENTO.size() + CategoriasIniciales.DE_RECAMBIO.size(), nuevas);
    }

    private void insertar(long id, int tipo, String descripcion) {
        new JdbcTemplate(dataSource).update(
                "INSERT INTO categoria (id_categoria, tipo_categoria, descripcion) VALUES (?, ?, ?)", id, tipo, descripcion);
    }

    private List<CategoriaEntity> todas() {
        em.clear();
        return em.getEntityManager().createQuery("SELECT c FROM CategoriaEntity c", CategoriaEntity.class).getResultList();
    }
}

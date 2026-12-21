package com.mantenimiento.springItv.services;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.text.Normalizer;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Categorías que tiene que haber siempre. Al arrancar, añade las que falten y no toca las que ya
 * existen (ni su nombre ni su número), así que lo ya apuntado sigue igual.
 *
 * Se insertan con el número siguiente al más alto: las categorías de la base se metieron a mano y
 * la secuencia categoria_seq no lleva la cuenta, así que usarla podría repetir un número.
 */
@Component
public class CategoriasIniciales implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(CategoriasIniciales.class);

    public static final int MANTENIMIENTO = 1;
    public static final int RECAMBIO = 2;

    static final List<String> DE_MANTENIMIENTO = List.of(
            "Revisión general",
            "Frenos (pastillas y discos)",
            "Distribución (correa o cadena)",
            "Batería",
            "Filtros (aire, habitáculo, combustible)",
            "Embrague",
            "Suspensión y amortiguadores",
            "Alineación y equilibrado",
            "Chapa y pintura",
            "Avería y diagnosis",
            "Otros");

    static final List<String> DE_RECAMBIO = List.of(
            "Filtros",
            "Pastillas de freno",
            "Líquido de frenos",
            "Anticongelante",
            "AdBlue");

    private final JdbcTemplate jdbc;

    public CategoriasIniciales(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void run(ApplicationArguments args) {
        int nuevas = completar();
        if (nuevas > 0) {
            log.info("Categorías añadidas: {}", nuevas);
        }
    }

    /**
     * Añade las que falten. Devuelve cuántas ha añadido (0 si ya estaban todas). Si el arranque
     * se corta a medias, el siguiente añade las que quedaron.
     */
    public int completar() {
        Set<String> existentes = new HashSet<>();
        jdbc.query("SELECT tipo_categoria, descripcion FROM categoria", fila -> {
            existentes.add(clave(fila.getInt(1), fila.getString(2)));
        });
        int nuevas = 0;
        nuevas += anadirFaltantes(MANTENIMIENTO, DE_MANTENIMIENTO, existentes);
        nuevas += anadirFaltantes(RECAMBIO, DE_RECAMBIO, existentes);
        return nuevas;
    }

    private int anadirFaltantes(int tipo, List<String> nombres, Set<String> existentes) {
        int nuevas = 0;
        for (String nombre : nombres) {
            if (existentes.add(clave(tipo, nombre))) {
                jdbc.update("INSERT INTO categoria (id_categoria, tipo_categoria, descripcion) "
                        + "SELECT COALESCE(MAX(id_categoria), 0) + 1, ?, ? FROM categoria", tipo, nombre);
                nuevas++;
            }
        }
        return nuevas;
    }

    /** Mismo tipo y mismo nombre sin contar mayúsculas, tildes ni espacios de más. */
    static String clave(int tipo, String nombre) {
        String sinTildes = Normalizer.normalize(nombre == null ? "" : nombre, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "");
        return tipo + "|" + sinTildes.trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }
}

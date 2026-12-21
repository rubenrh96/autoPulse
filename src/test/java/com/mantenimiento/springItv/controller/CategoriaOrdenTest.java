package com.mantenimiento.springItv.controller;

import com.mantenimiento.springItv.dto.CategoriaDto;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Las categorías salen en orden alfabético, sin liarse con acentos ni mayúsculas, y «Otros» al final. */
class CategoriaOrdenTest {

    private static CategoriaDto categoria(String nombre) {
        CategoriaDto c = new CategoriaDto();
        c.setNombre(nombre);
        return c;
    }

    @Test
    void ordenAlfabeticoConOtrosAlFinal() {
        List<String> nombres = Stream.of("Recambio pieza", "Otros", "Cambio aceite/filtro del motor",
                        "Aire acondicionado", "Avería y diagnosis", "Batería", "alineación y equilibrado",
                        "Embrague", "Revisión general")
                .map(CategoriaOrdenTest::categoria)
                .sorted(CategoriaRestController.EN_ORDEN)
                .map(CategoriaDto::getNombre)
                .collect(Collectors.toList());
        assertEquals(List.of("Aire acondicionado", "alineación y equilibrado", "Avería y diagnosis", "Batería",
                "Cambio aceite/filtro del motor", "Embrague", "Recambio pieza", "Revisión general", "Otros"), nombres);
    }
}

package com.mantenimiento.springItv.services;

import com.mantenimiento.springItv.entities.MantenimientoEntity;
import com.mantenimiento.springItv.entities.NeumaticoEntity;

import java.text.Normalizer;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.regex.Pattern;

/**
 * El plan de mantenimiento, sin Spring ni base: las tareas con sus intervalos recomendados, cómo
 * se reconoce en los registros que una tarea se hizo y cuándo toca la siguiente. Los intervalos
 * son orientativos (los de un turismo normal); cada persona puede cambiarlos para su coche.
 */
public final class PlanMantenimiento {

    public static final String ACEITE_MOTOR = "ACEITE_MOTOR";
    public static final String ACEITE_CAJA = "ACEITE_CAJA";

    /** Una tarea del plan. «encaja» mira el texto de un mantenimiento (descripción + categoría). */
    public record Tarea(String clave, String nombre, String explica, Integer cadaKm, Integer cadaMeses,
                        Predicate<String> encaja, boolean cuentanNeumaticos) {}

    /** Una vez que se hizo, sacada de un registro o de «la última vez fue…». */
    public record Hecho(LocalDate fecha, Integer km, String descripcion) {}

    /** Cómo está una tarea hoy. Sin última vez conocida, todo lo de «próxima» va vacío. */
    public record Estado(Integer ultimoKm, LocalDate ultimaFecha, String ultimaDesde, String ultimaDescripcion,
                         Integer kmObjetivo, Integer kmRestantes, LocalDate fechaObjetivo, Integer diasRestantes,
                         String urgencia, String vence) {
        public boolean conDatos() {
            return urgencia != null;
        }
    }

    // Mismo criterio que los avisos de siempre (AlertasCalculator): «aceite» y si es de la caja.
    private static final Pattern CAJA = Pattern.compile(
            "(caja|automatic|transmision|del cambio|de cambio|cambio de marchas|dsg|valvulina)");
    private static final Pattern FILTROS = Pattern.compile(
            "(^|\\W)filtros \\(aire|filtros? (de )?(aire|habitaculo|polen|antipolen|combustible|gasoil|gasoleo|gasolina)");
    private static final Pattern FRENOS = Pattern.compile("pastilla|discos? de freno|zapata|(^|\\W)frenos?(\\W|$)");
    private static final Pattern LIQUIDO_FRENOS = Pattern.compile("liquido de frenos?");

    public static final List<Tarea> TAREAS = List.of(
            new Tarea(ACEITE_MOTOR, "Aceite y filtro del motor",
                    "El aceite viejo protege peor el motor; es lo más barato de cuidar.", 20_000, 12,
                    t -> t.contains("aceite") && !CAJA.matcher(t).find(), false),
            new Tarea(ACEITE_CAJA, "Aceite de la caja de cambios",
                    "Alarga la vida de la caja, sobre todo si es automática.", 60_000, null,
                    t -> t.contains("aceite") && CAJA.matcher(t).find(), false),
            new Tarea("FILTROS", "Filtros de aire y habitáculo",
                    "Un filtro sucio hace gastar más y deja pasar polvo y polen al coche.", 30_000, 24,
                    t -> FILTROS.matcher(t).find(), false),
            new Tarea("FRENOS", "Revisar los frenos",
                    "Mirar el grosor de pastillas y discos antes de que chirríen.", 30_000, null,
                    t -> FRENOS.matcher(t.replaceAll("liquido de frenos?", "")).find(), false),
            new Tarea("LIQUIDO_FRENOS", "Líquido de frenos",
                    "Coge humedad con el tiempo y frena peor, aunque el coche ande poco.", null, 24,
                    t -> LIQUIDO_FRENOS.matcher(t).find(), false),
            new Tarea("DISTRIBUCION", "Correa o cadena de distribución",
                    "Si se rompe, el motor puede quedar destrozado. Mira cada cuánto dice tu libro.", 120_000, 72,
                    t -> t.contains("distribucion"), false),
            new Tarea("NEUMATICOS", "Neumáticos",
                    "Con el uso y con los años la goma se endurece y agarra menos.", 40_000, 60,
                    t -> t.contains("neumatic"), true),
            new Tarea("BATERIA", "Batería",
                    "Suelen durar unos 4 o 5 años; mejor cambiarla antes de que te deje tirado.", null, 48,
                    t -> t.contains("bateria"), false),
            new Tarea("ANTICONGELANTE", "Anticongelante (líquido refrigerante)",
                    "Evita que el motor se caliente en verano o se congele en invierno.", null, 48,
                    t -> t.contains("anticongelante") || t.contains("refrigerante"), false));

    private PlanMantenimiento() {}

    public static Optional<Tarea> tarea(String clave) {
        return TAREAS.stream().filter(t -> t.clave().equals(clave)).findFirst();
    }

    /** Las veces que los registros del coche dicen que se hizo esta tarea. */
    public static List<Hecho> hechosDe(Tarea tarea, List<MantenimientoEntity> mantenimientos,
                                       List<NeumaticoEntity> neumaticos) {
        List<Hecho> res = new ArrayList<>();
        for (MantenimientoEntity m : mantenimientos) {
            if (tarea.encaja().test(texto(m))) {
                res.add(new Hecho(AlertasCalculator.aLocalDate(m.getFecha()),
                        m.getKmMantenimiento() > 0 ? m.getKmMantenimiento() : null,
                        m.getDescripcion()));
            }
        }
        if (tarea.cuentanNeumaticos()) {
            for (NeumaticoEntity n : neumaticos) {
                String que = ((n.getMarca() == null ? "" : n.getMarca()) + " "
                        + (n.getModelo() == null ? "" : n.getModelo())).trim();
                res.add(new Hecho(AlertasCalculator.aLocalDate(n.getFechaMontaje()),
                        n.getKmMontaje() > 0 ? n.getKmMontaje() : null,
                        que.isEmpty() ? "Neumáticos montados" : "Neumáticos " + que));
            }
        }
        return res;
    }

    /**
     * Cuándo se hizo por última vez (lo más reciente entre registros y lo apuntado a mano) y
     * cuándo toca la siguiente: lo que llegue antes, los km o la fecha.
     */
    public static Estado calcular(Integer cadaKm, Integer cadaMeses, List<Hecho> hechos,
                                  Integer manualKm, LocalDate manualFecha, int kmCoche, LocalDate hoy) {
        Hecho ultimo = hechos.stream()
                .max(Comparator.comparing(Hecho::fecha, Comparator.nullsFirst(Comparator.naturalOrder()))
                        .thenComparing(Hecho::km, Comparator.nullsFirst(Comparator.naturalOrder())))
                .orElse(null);
        Integer ultimoKm = hechos.stream().map(Hecho::km).filter(k -> k != null)
                .max(Integer::compare).orElse(null);
        LocalDate ultimaFecha = ultimo != null ? ultimo.fecha() : null;
        String desde = ultimo != null ? "registro" : null;
        String descripcion = ultimo != null ? ultimo.descripcion() : null;

        boolean manualMasNuevo = manualFecha != null && (ultimaFecha == null || manualFecha.isAfter(ultimaFecha))
                || manualFecha == null && manualKm != null && (ultimoKm == null || manualKm > ultimoKm);
        if (manualKm != null && (ultimoKm == null || manualKm > ultimoKm)) ultimoKm = manualKm;
        if (manualFecha != null && (ultimaFecha == null || manualFecha.isAfter(ultimaFecha))) ultimaFecha = manualFecha;
        if (manualMasNuevo) {
            desde = "manual";
            descripcion = null;
        }

        Integer kmObjetivo = cadaKm != null && ultimoKm != null ? ultimoKm + cadaKm : null;
        Integer kmRestantes = kmObjetivo != null ? kmObjetivo - kmCoche : null;
        LocalDate fechaObjetivo = cadaMeses != null && ultimaFecha != null ? ultimaFecha.plusMonths(cadaMeses) : null;
        Integer diasRestantes = fechaObjetivo != null ? (int) ChronoUnit.DAYS.between(hoy, fechaObjetivo) : null;

        String porKm = kmRestantes != null ? AlertasCalculator.urgenciaPorKm(kmRestantes) : null;
        String porFecha = diasRestantes != null ? AlertasCalculator.urgenciaPorDias(diasRestantes) : null;
        String urgencia;
        String vence;
        if (porKm == null && porFecha == null) {
            urgencia = null;
            vence = null;
        } else if (porFecha == null) {
            urgencia = porKm;
            vence = "km";
        } else if (porKm == null) {
            urgencia = porFecha;
            vence = "fecha";
        } else {
            int r = Integer.compare(peso(porKm), peso(porFecha));
            // Empate: unos 40 km al día (15.000 al año) para comparar km con días.
            boolean antesKm = r > 0 || r == 0 && kmRestantes / 40.0 <= diasRestantes;
            urgencia = antesKm ? porKm : porFecha;
            vence = antesKm ? "km" : "fecha";
        }
        return new Estado(ultimoKm, ultimaFecha, desde, descripcion,
                kmObjetivo, kmRestantes, fechaObjetivo, diasRestantes, urgencia, vence);
    }

    private static int peso(String urgencia) {
        return switch (urgencia) {
            case AlertasCalculator.DANGER -> 2;
            case AlertasCalculator.WARNING -> 1;
            default -> 0;
        };
    }

    /** Descripción + categoría, en minúsculas y sin acentos. */
    static String texto(MantenimientoEntity m) {
        String desc = m.getDescripcion() != null ? m.getDescripcion() : "";
        String cat = m.getCategoria() != null && m.getCategoria().getDescripcion() != null
                ? m.getCategoria().getDescripcion() : "";
        return normalizar(desc + " " + cat);
    }

    static String normalizar(String s) {
        return Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
    }
}

package com.mantenimiento.springItv.dto;

import lombok.Builder;
import lombok.Getter;

/**
 * Una tarea del plan de mantenimiento de un coche, ya calculada. Si no se sabe cuándo se hizo
 * la última vez, urgencia, objetivos y restantes van vacíos («sin datos»).
 */
@Getter
@Builder
public class PlanTareaDto {
    private final String clave;
    private final String nombre;
    /** Una frase de por qué importa. */
    private final String explica;
    private final boolean activa;
    private final Integer cadaKm;
    private final Integer cadaMeses;
    private final Integer recomendadoKm;
    private final Integer recomendadoMeses;
    /** Si cada cuánto o activa no son los recomendados. */
    private final boolean cambiada;

    private final Integer ultimoKm;
    private final String ultimaFecha;        // yyyy-MM-dd
    /** registro | manual | null */
    private final String ultimaDesde;
    /** Texto del registro que cuenta como última vez. */
    private final String ultimaDescripcion;
    /** Lo apuntado a mano en «la última vez fue…», para poder editarlo. */
    private final Integer manualKm;
    private final String manualFecha;

    private final Integer kmObjetivo;
    private final Integer kmRestantes;       // negativo = pasado
    private final String fechaObjetivo;      // yyyy-MM-dd
    private final Integer diasRestantes;     // negativo = pasado
    /** ok | warning | danger | null (sin datos o apagada) */
    private final String urgencia;
    /** km | fecha | null: qué llega antes. */
    private final String vence;
}

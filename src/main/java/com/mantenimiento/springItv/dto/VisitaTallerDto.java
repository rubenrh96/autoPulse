package com.mantenimiento.springItv.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

/** Lo que la API devuelve de una visita al taller. Fechas en yyyy-MM-dd. */
@Getter
@Setter
@NoArgsConstructor
public class VisitaTallerDto {
    private Integer idVisita;
    private String matricula;
    private String taller;
    private String telefono;
    private String fechaEntrada;
    private Integer kmEntrada;
    private String motivo;
    private String fechaPrevista;
    private Double presupuesto;
    /** EN_TALLER, LISTO o RECOGIDO. */
    private String estado;
    private String fechaSalida;
    private Double importeFinal;
    private List<NotaTallerDto> notas = new ArrayList<>();
    /** Los mantenimientos que se crearon al recogerlo (los que sigan existiendo). */
    private List<MantenimientoDto> trabajos = new ArrayList<>();

    @Getter
    @Setter
    @NoArgsConstructor
    public static class NotaTallerDto {
        private Integer idNota;
        /** yyyy-MM-ddTHH:mm, hora de España. */
        private String fecha;
        private String texto;
        private Double importe;
    }
}

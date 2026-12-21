package com.mantenimiento.springItv.entities;

import lombok.Getter;
import lombok.Setter;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.FetchType;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.JoinColumn;
import javax.persistence.ManyToOne;
import javax.persistence.SequenceGenerator;
import javax.persistence.Table;
import javax.persistence.UniqueConstraint;
import java.time.LocalDate;

/**
 * Lo que la persona ha cambiado de una tarea del plan de mantenimiento de un coche: cada cuánto
 * toca, si la quiere vigilar y, si no hay registro, cuándo se hizo la última vez. Sin fila, la
 * tarea usa los valores recomendados de PlanMantenimiento.
 */
@Getter
@Setter
@Entity
@Table(name = "PLAN_TAREA", uniqueConstraints = @UniqueConstraint(columnNames = {"COCHE", "CLAVE"}))
public class PlanTareaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "plan_tarea_seq_gen")
    @SequenceGenerator(name = "plan_tarea_seq_gen", sequenceName = "plan_tarea_seq", allocationSize = 1)
    @Column(name = "ID_PLAN_TAREA")
    private Long idPlanTarea;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "COCHE", referencedColumnName = "MATRICULA", nullable = false)
    private CocheEntity coche;

    @Column(name = "CLAVE", nullable = false, length = 30)
    private String clave;

    /** Cada cuántos km; vacío = no se mira por km. */
    @Column(name = "CADA_KM")
    private Integer cadaKm;

    /** Cada cuántos meses; vacío = no se mira por tiempo. */
    @Column(name = "CADA_MESES")
    private Integer cadaMeses;

    @Column(name = "ACTIVA", nullable = false)
    private boolean activa;

    /** «La última vez fue…», cuando no hay un registro que lo diga. */
    @Column(name = "ULTIMO_KM")
    private Integer ultimoKm;

    @Column(name = "ULTIMA_FECHA")
    private LocalDate ultimaFecha;
}

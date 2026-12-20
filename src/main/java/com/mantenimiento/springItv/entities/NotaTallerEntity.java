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
import java.time.LocalDateTime;

/** Una novedad de la visita al taller: lo que te han dicho, con la hora y, si cambia, el precio. */
@Getter
@Setter
@Entity
@Table(name = "NOTA_TALLER")
public class NotaTallerEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "nota_taller_seq_generator")
    @SequenceGenerator(name = "nota_taller_seq_generator", sequenceName = "nota_taller_seq", allocationSize = 1)
    @Column(name = "ID_NOTA")
    private Integer idNota;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ID_VISITA", nullable = false)
    private VisitaTallerEntity visita;

    @Column(name = "FECHA", nullable = false)
    private LocalDateTime fecha;

    @Column(name = "TEXTO", length = 1000, nullable = false)
    private String texto;

    /** El nuevo presupuesto, si la novedad lo cambia. */
    @Column(name = "IMPORTE")
    private Double importe;
}

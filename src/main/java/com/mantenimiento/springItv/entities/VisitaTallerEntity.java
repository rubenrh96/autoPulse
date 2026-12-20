package com.mantenimiento.springItv.entities;

import lombok.Getter;
import lombok.Setter;

import javax.persistence.CascadeType;
import javax.persistence.CollectionTable;
import javax.persistence.Column;
import javax.persistence.ElementCollection;
import javax.persistence.Entity;
import javax.persistence.EnumType;
import javax.persistence.Enumerated;
import javax.persistence.FetchType;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.JoinColumn;
import javax.persistence.ManyToOne;
import javax.persistence.OneToMany;
import javax.persistence.OrderBy;
import javax.persistence.SequenceGenerator;
import javax.persistence.Table;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Una visita al taller: desde que dejas el coche hasta que lo recoges. Mientras dura se apuntan
 * las novedades (lo que te dicen); al recogerlo, cada trabajo pasa a ser un mantenimiento normal.
 *
 * Tablas nuevas (VISITA_TALLER, NOTA_TALLER y VISITA_TALLER_TRABAJO): no se toca ninguna de las
 * que ya había. Los mantenimientos creados se enlazan desde aquí, no desde MANTENIMIENTO.
 */
@Getter
@Setter
@Entity
@Table(name = "VISITA_TALLER")
public class VisitaTallerEntity {

    public enum Estado { EN_TALLER, LISTO, RECOGIDO }

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "visita_taller_seq_generator")
    @SequenceGenerator(name = "visita_taller_seq_generator", sequenceName = "visita_taller_seq", allocationSize = 1)
    @Column(name = "ID_VISITA")
    private Integer idVisita;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "MATRICULA", referencedColumnName = "MATRICULA", nullable = false)
    private CocheEntity coche;

    @Column(name = "TALLER", length = 120)
    private String taller;

    @Column(name = "TELEFONO", length = 30)
    private String telefono;

    @Column(name = "FECHA_ENTRADA", nullable = false)
    private LocalDate fechaEntrada;

    @Column(name = "KM_ENTRADA")
    private Integer kmEntrada;

    @Column(name = "MOTIVO", length = 1000)
    private String motivo;

    @Column(name = "FECHA_PREVISTA")
    private LocalDate fechaPrevista;

    /** Lo que te han dicho que costará; cambia con cada novedad que trae importe. No es un gasto. */
    @Column(name = "PRESUPUESTO")
    private Double presupuesto;

    @Enumerated(EnumType.STRING)
    @Column(name = "ESTADO", length = 20, nullable = false)
    private Estado estado = Estado.EN_TALLER;

    @Column(name = "FECHA_SALIDA")
    private LocalDate fechaSalida;

    /** Lo pagado al recogerlo: la suma de los trabajos. */
    @Column(name = "IMPORTE_FINAL")
    private Double importeFinal;

    @OneToMany(mappedBy = "visita", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    @OrderBy("fecha ASC, idNota ASC")
    private List<NotaTallerEntity> notas = new ArrayList<>();

    /** Los mantenimientos que se crearon al recogerlo (ID_FACTURA de MANTENIMIENTO). */
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "VISITA_TALLER_TRABAJO", joinColumns = @JoinColumn(name = "ID_VISITA"))
    @Column(name = "ID_FACTURA")
    private Set<Integer> idsMantenimiento = new HashSet<>();

    public boolean estaAbierta() {
        return estado != Estado.RECOGIDO;
    }
}

package com.mantenimiento.springItv.entities;

import lombok.Getter;
import lombok.Setter;

import javax.persistence.*;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

@Getter
@Setter
@Entity
@Table(name = "COCHE")
public class CocheEntity {

    @Id
    @Column(name = "MATRICULA")
    private String matricula;

    @Column(name = "MARCA")
    private String marca;

    @Column(name = "MODELO")
    private String modelo;

    @Column(name = "COLOR")
    private String color;

    @Column(name = "CV")
    private int cv;
    
    @Column(name = "ANO")
    private int ano;
    
    @Column(name = "KILOMETROS")
    private int kilometros;

    /** Último día en que se apuntaron los km (vacío si no se sabe). Para preguntar una vez al mes. */
    @Column(name = "KM_ACTUALIZADOS")
    private LocalDate kmActualizados;

    @OneToMany(mappedBy = "coche", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    private Set<ItvEntity> itvs;

    @OneToMany(mappedBy = "coche", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    private Set<MantenimientoEntity> mantenimientos;

    @OneToMany(mappedBy = "coche", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    private List<RepostajeEntity> repostajes;

    @OneToMany(mappedBy = "coche", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    private List<NeumaticoEntity> neumaticos;

    @OneToMany(mappedBy = "coche", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    private Set<SeguroEntity> seguros;

    @ManyToOne
    @JoinColumn(name = "USUARIO", referencedColumnName = "id")
    private UsuarioEntity usuario;
}

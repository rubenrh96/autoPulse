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
import java.time.Instant;

/**
 * Un enlace para poner una contraseña nueva, enviado por correo. Se guarda solo la huella
 * (SHA-256) del código: quien lea la base no puede usar los enlaces. Vale una hora y una vez.
 */
@Getter
@Setter
@Entity
@Table(name = "RECUPERACION_CLAVE")
public class RecuperacionClaveEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "recuperacion_clave_seq_gen")
    @SequenceGenerator(name = "recuperacion_clave_seq_gen", sequenceName = "recuperacion_clave_seq", allocationSize = 1)
    @Column(name = "ID_RECUPERACION")
    private Long idRecuperacion;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "USUARIO_ID", nullable = false)
    private UsuarioEntity usuario;

    @Column(name = "HUELLA", nullable = false, unique = true, length = 64)
    private String huella;

    @Column(name = "CREADA", nullable = false)
    private Instant creada;

    @Column(name = "CADUCA", nullable = false)
    private Instant caduca;

    @Column(name = "USADA", nullable = false)
    private boolean usada;
}

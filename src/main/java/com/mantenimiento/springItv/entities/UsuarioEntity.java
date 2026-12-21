package com.mantenimiento.springItv.entities;

import javax.persistence.*;

import lombok.Getter;
import lombok.Setter;
import javax.persistence.Table;
import java.time.Instant;
import java.util.Set;

@Entity
@Getter
@Setter
@Table(name = "USUARIO")
public class UsuarioEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String username;

    @Column(nullable = false)
    private String nombre;

    @Column(nullable = false)
    private String apellidos;

    @Column(nullable = false)
    private String password;

    @Column(nullable = false, unique = true)
    private String email;

    /**
     * Cuándo se cambió la contraseña por última vez (vacío si nunca). Las sesiones abiertas antes
     * de esa hora dejan de valer: así un móvil perdido sale de la cuenta al cambiarla.
     */
    @Column(name = "CLAVE_CAMBIADA")
    private Instant claveCambiada;

    @OneToMany(mappedBy = "usuario", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    private Set<CocheEntity> coches;

    @OneToMany(mappedBy = "usuario", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    private Set<RecambioEntity> recambios;
}

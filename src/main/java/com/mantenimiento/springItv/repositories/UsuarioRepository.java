package com.mantenimiento.springItv.repositories;

import com.mantenimiento.springItv.entities.UsuarioEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface UsuarioRepository extends JpaRepository<UsuarioEntity, Long> {
    UsuarioEntity findByUsername(String username);

    UsuarioEntity findByEmail(String email);

    /** Para recuperar la contraseña: el email tal y como lo escriba la persona. */
    UsuarioEntity findFirstByEmailIgnoreCase(String email);

    /**
     * Borra la fila del usuario sin pasar por la entidad: con delete() normal, sus colecciones
     * EAGER con cascade ALL podían volver a guardar lo que se acababa de borrar.
     */
    @Modifying
    @Query("DELETE FROM UsuarioEntity u WHERE u.id = :id")
    void borrarPorId(Long id);
}


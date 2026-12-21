package com.mantenimiento.springItv.repositories;

import com.mantenimiento.springItv.entities.RecuperacionClaveEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;

public interface RecuperacionClaveRepository extends JpaRepository<RecuperacionClaveEntity, Long> {

    Optional<RecuperacionClaveEntity> findByHuella(String huella);

    Optional<RecuperacionClaveEntity> findFirstByUsuarioIdOrderByCreadaDesc(Long usuarioId);

    @Modifying
    @Query("DELETE FROM RecuperacionClaveEntity r WHERE r.usuario.id = :usuarioId")
    void borrarDeUsuario(Long usuarioId);
}

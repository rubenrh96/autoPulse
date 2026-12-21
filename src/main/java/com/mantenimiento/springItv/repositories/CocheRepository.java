package com.mantenimiento.springItv.repositories;

import org.springframework.data.jpa.repository.JpaRepository;

import com.mantenimiento.springItv.entities.CocheEntity;
import org.springframework.data.jpa.repository.*;
import javax.transaction.Transactional;
import java.util.List;

public interface CocheRepository extends JpaRepository<CocheEntity, String> {

    List<CocheEntity> findByUsuarioId(Long usuarioId);

    @Modifying
    @Transactional
    @Query("""
        UPDATE CocheEntity c
        SET c.kilometros = :nuevoKm, c.kmActualizados = CURRENT_DATE
        WHERE c.matricula  = :matricula
          AND (:nuevoKm > c.kilometros)
    """)
    void actualizarKilometraje(String matricula, Integer nuevoKm);

    // Borrado de un coche con DELETE directo, como el resto de repositorios. deleteById() no
    // servía: el usuario carga sus coches EAGER con cascade ALL, así que al hacer flush el coche
    // volvía a quedar persistido y el borrado se anulaba sin error (204 y el coche seguía ahí).
    // Los registros del coche van primero para no depender de un ON DELETE CASCADE en la base.
    @Modifying
    @Query("DELETE FROM ItvEntity x WHERE x.coche.matricula = :matricula")
    void borrarItvsDe(String matricula);

    @Modifying
    @Query("DELETE FROM MantenimientoEntity x WHERE x.coche.matricula = :matricula")
    void borrarMantenimientosDe(String matricula);

    @Modifying
    @Query("DELETE FROM RepostajeEntity x WHERE x.coche.matricula = :matricula")
    void borrarRepostajesDe(String matricula);

    @Modifying
    @Query("DELETE FROM NeumaticoEntity x WHERE x.coche.matricula = :matricula")
    void borrarNeumaticosDe(String matricula);

    @Modifying
    @Query("DELETE FROM SeguroEntity x WHERE x.coche.matricula = :matricula")
    void borrarSegurosDe(String matricula);

    @Modifying
    @Query("DELETE FROM CocheEntity c WHERE c.matricula = :matricula")
    void borrarPorMatricula(String matricula);
}

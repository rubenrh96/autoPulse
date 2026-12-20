package com.mantenimiento.springItv.repositories;

import com.mantenimiento.springItv.entities.VisitaTallerEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface VisitaTallerRepository extends JpaRepository<VisitaTallerEntity, Integer> {

    List<VisitaTallerEntity> findByCocheMatriculaOrderByFechaEntradaDescIdVisitaDesc(String matricula);

    boolean existsByCocheMatriculaAndEstadoNot(String matricula, VisitaTallerEntity.Estado estado);

    @Query("""
        SELECT DISTINCT v FROM VisitaTallerEntity v
        WHERE v.coche.usuario.id = :usuarioId
          AND v.estado <> :cerrada
        ORDER BY v.fechaEntrada ASC
        """)
    List<VisitaTallerEntity> visitasDeUsuarioSalvo(Long usuarioId, VisitaTallerEntity.Estado cerrada);

    /** Las visitas sin recoger de todos los coches del usuario, de la más antigua a la más nueva. */
    default List<VisitaTallerEntity> abiertasDeUsuario(Long usuarioId) {
        return visitasDeUsuarioSalvo(usuarioId, VisitaTallerEntity.Estado.RECOGIDO);
    }
}

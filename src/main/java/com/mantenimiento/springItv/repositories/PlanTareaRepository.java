package com.mantenimiento.springItv.repositories;

import com.mantenimiento.springItv.entities.PlanTareaEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface PlanTareaRepository extends JpaRepository<PlanTareaEntity, Long> {

    List<PlanTareaEntity> findByCocheMatricula(String matricula);

    Optional<PlanTareaEntity> findByCocheMatriculaAndClave(String matricula, String clave);

    @Modifying
    @Query("DELETE FROM PlanTareaEntity p WHERE p.coche.matricula = :matricula")
    void borrarDeCoche(String matricula);
}

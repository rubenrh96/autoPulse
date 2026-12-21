package com.mantenimiento.springItv.services;

import java.util.List;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mantenimiento.springItv.entities.CocheEntity;
import com.mantenimiento.springItv.repositories.CocheRepository;
import com.mantenimiento.springItv.repositories.PlanTareaRepository;
import com.mantenimiento.springItv.repositories.VisitaTallerRepository;

@Service
public class CocheService {
	
	@Autowired
    private CocheRepository cocheRepository;

	@Autowired
	private VisitaTallerRepository visitaTallerRepository;

	@Autowired
	private PlanTareaRepository planTareaRepository;
	
	public List<CocheEntity> listarCoches(){
		return cocheRepository.findAll();
	}
	
	public Optional<CocheEntity> obtenerPorId(String id){
		return cocheRepository.findById(id);
	}

    public CocheEntity guardarCoche(CocheEntity coche) {
        return cocheRepository.save(coche);
    }

    /**
     * Borra el coche y todos sus registros (visitas al taller, ITV, mantenimientos, repostajes,
     * neumáticos, seguros).
     */
    @Transactional
    public void eliminarCoche(String matricula) {
        // Las visitas van con sus novedades y su lista de trabajos: se borran como entidades, y se
        // fuerza a que vayan ya a la base. Si no, los DELETE directos de abajo (y el del coche) se
        // ejecutarían antes y la base rechazaría borrar un coche que aún tiene visitas.
        visitaTallerRepository.deleteAll(
                visitaTallerRepository.findByCocheMatriculaOrderByFechaEntradaDescIdVisitaDesc(matricula));
        visitaTallerRepository.flush();
        cocheRepository.borrarItvsDe(matricula);
        cocheRepository.borrarMantenimientosDe(matricula);
        cocheRepository.borrarRepostajesDe(matricula);
        cocheRepository.borrarNeumaticosDe(matricula);
        cocheRepository.borrarSegurosDe(matricula);
        planTareaRepository.borrarDeCoche(matricula);
        cocheRepository.borrarPorMatricula(matricula);
    }

	public List<CocheEntity> listarCochesPorUsuario(Long usuarioId) {
		return cocheRepository.findByUsuarioId(usuarioId);
	}

	public void actualizarKilometros(String matricula, int kilometros){
		cocheRepository.actualizarKilometraje(matricula, kilometros);
	}
}

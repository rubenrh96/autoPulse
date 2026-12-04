package com.mantenimiento.springItv.services;

import java.util.List;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mantenimiento.springItv.entities.CocheEntity;
import com.mantenimiento.springItv.repositories.CocheRepository;

@Service
public class CocheService {
	
	@Autowired
    private CocheRepository cocheRepository;
	
	public List<CocheEntity> listarCoches(){
		return cocheRepository.findAll();
	}
	
	public Optional<CocheEntity> obtenerPorId(String id){
		return cocheRepository.findById(id);
	}

    public CocheEntity guardarCoche(CocheEntity coche) {
        return cocheRepository.save(coche);
    }

    /** Borra el coche y todos sus registros (ITV, mantenimientos, repostajes, neumáticos, seguros). */
    @Transactional
    public void eliminarCoche(String matricula) {
        cocheRepository.borrarItvsDe(matricula);
        cocheRepository.borrarMantenimientosDe(matricula);
        cocheRepository.borrarRepostajesDe(matricula);
        cocheRepository.borrarNeumaticosDe(matricula);
        cocheRepository.borrarSegurosDe(matricula);
        cocheRepository.borrarPorMatricula(matricula);
    }

	public List<CocheEntity> listarCochesPorUsuario(Long usuarioId) {
		return cocheRepository.findByUsuarioId(usuarioId);
	}

	public void actualizarKilometros(String matricula, int kilometros){
		cocheRepository.actualizarKilometraje(matricula, kilometros);
	}
}

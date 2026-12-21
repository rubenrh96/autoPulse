package com.mantenimiento.springItv.services;

import com.mantenimiento.springItv.entities.CocheEntity;
import com.mantenimiento.springItv.repositories.CocheRepository;
import com.mantenimiento.springItv.repositories.RecambioRepository;
import com.mantenimiento.springItv.repositories.RecuperacionClaveRepository;
import com.mantenimiento.springItv.repositories.UsuarioRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.persistence.EntityManager;
import java.util.List;
import java.util.stream.Collectors;

/** Borrar la cuenta entera: coches con todo lo apuntado, recambios, enlaces de recuperación y el usuario. */
@Service
public class CuentaService {

    private final CocheRepository cocheRepository;
    private final CocheService cocheService;
    private final RecambioRepository recambioRepository;
    private final RecuperacionClaveRepository recuperacionClaveRepository;
    private final UsuarioRepository usuarioRepository;
    private final EntityManager em;

    public CuentaService(CocheRepository cocheRepository, CocheService cocheService,
                         RecambioRepository recambioRepository,
                         RecuperacionClaveRepository recuperacionClaveRepository,
                         UsuarioRepository usuarioRepository, EntityManager em) {
        this.cocheRepository = cocheRepository;
        this.cocheService = cocheService;
        this.recambioRepository = recambioRepository;
        this.recuperacionClaveRepository = recuperacionClaveRepository;
        this.usuarioRepository = usuarioRepository;
        this.em = em;
    }

    /**
     * Todo o nada: si algo falla, no se borra nada. Antes de borrar se vacía la caché de JPA,
     * para que el usuario y sus coches cargados en memoria no se vuelvan a guardar al final.
     */
    @Transactional
    public void borrar(Long usuarioId) {
        List<String> matriculas = cocheRepository.findByUsuarioId(usuarioId).stream()
                .map(CocheEntity::getMatricula)
                .collect(Collectors.toList());
        em.flush();
        em.clear();
        for (String matricula : matriculas) {
            cocheService.eliminarCoche(matricula);
        }
        recambioRepository.borrarDeUsuario(usuarioId);
        recuperacionClaveRepository.borrarDeUsuario(usuarioId);
        usuarioRepository.borrarPorId(usuarioId);
        em.flush();
        em.clear();
    }
}

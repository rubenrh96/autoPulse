package com.mantenimiento.springItv.services;

import com.mantenimiento.springItv.dto.AlertaVehiculoDto;
import com.mantenimiento.springItv.dto.PlanTareaDto;
import com.mantenimiento.springItv.dto.PlanTareaRequestDto;
import com.mantenimiento.springItv.entities.CocheEntity;
import com.mantenimiento.springItv.entities.MantenimientoEntity;
import com.mantenimiento.springItv.entities.NeumaticoEntity;
import com.mantenimiento.springItv.entities.PlanTareaEntity;
import com.mantenimiento.springItv.exception.ErrorApi;
import com.mantenimiento.springItv.repositories.PlanTareaRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * El plan de mantenimiento de cada coche: las tareas de PlanMantenimiento con lo que la persona
 * haya cambiado (PLAN_TAREA) y lo que dicen sus registros.
 */
@Service
public class PlanService {

    private final PlanTareaRepository repositorio;
    private final MantenimientoService mantenimientoService;
    private final NeumaticoService neumaticoService;

    public PlanService(PlanTareaRepository repositorio, MantenimientoService mantenimientoService,
                       NeumaticoService neumaticoService) {
        this.repositorio = repositorio;
        this.mantenimientoService = mantenimientoService;
        this.neumaticoService = neumaticoService;
    }

    /** Lo cambiado por la persona en cada tarea de este coche, por clave. */
    public Map<String, PlanTareaEntity> ajustes(String matricula) {
        return repositorio.findByCocheMatricula(matricula).stream()
                .collect(Collectors.toMap(PlanTareaEntity::getClave, Function.identity(), (a, b) -> a));
    }

    @Transactional(readOnly = true)
    public List<PlanTareaDto> plan(CocheEntity coche, LocalDate hoy) {
        String mat = coche.getMatricula();
        Map<String, PlanTareaEntity> ajustes = ajustes(mat);
        List<MantenimientoEntity> mants = mantenimientoService.listarMantenimientos(mat);
        List<NeumaticoEntity> neums = neumaticoService.listarNeumaticos(mat);
        List<PlanTareaDto> res = new ArrayList<>();
        for (PlanMantenimiento.Tarea t : PlanMantenimiento.TAREAS) {
            res.add(dto(t, ajustes.get(t.clave()), coche, mants, neums, hoy));
        }
        return res;
    }

    /** Avisos de las tareas vigiladas con datos (para GET /api/alertas?plan=true). */
    @Transactional(readOnly = true)
    public List<AlertaVehiculoDto> alertas(CocheEntity coche, LocalDate hoy) {
        List<AlertaVehiculoDto> res = new ArrayList<>();
        for (PlanTareaDto t : plan(coche, hoy)) {
            if (!t.isActiva() || t.getUrgencia() == null) continue;
            boolean aceite = PlanMantenimiento.ACEITE_MOTOR.equals(t.getClave())
                    || PlanMantenimiento.ACEITE_CAJA.equals(t.getClave());
            res.add(AlertaVehiculoDto.builder()
                    .id(coche.getMatricula() + "-" + t.getClave().toLowerCase())
                    .matricula(coche.getMatricula())
                    .tipo(aceite ? t.getClave() : "PLAN")
                    .clave(t.getClave())
                    .titulo(t.getNombre())
                    .urgencia(t.getUrgencia())
                    .vence(t.getVence())
                    .fechaObjetivo(t.getFechaObjetivo())
                    .diasRestantes(t.getDiasRestantes())
                    .kmObjetivo(t.getKmObjetivo())
                    .kmRestantes(t.getKmRestantes())
                    .ultimoKm(t.getUltimoKm())
                    .ultimaFecha(t.getUltimaFecha())
                    .build());
        }
        return res;
    }

    @Transactional
    public PlanTareaDto guardar(CocheEntity coche, String clave, PlanTareaRequestDto datos, LocalDate hoy) {
        PlanMantenimiento.Tarea tarea = PlanMantenimiento.tarea(clave)
                .orElseThrow(() -> new ErrorApi(HttpStatus.NOT_FOUND, "Esa tarea no está en el plan."));
        if (datos.isActiva() && datos.getCadaKm() == null && datos.getCadaMeses() == null) {
            throw new ErrorApi(HttpStatus.BAD_REQUEST, "Pon cada cuántos km, cada cuántos meses o las dos cosas.");
        }
        if (datos.getUltimoKm() != null && datos.getUltimoKm() > coche.getKilometros()) {
            throw new ErrorApi(HttpStatus.BAD_REQUEST, "Son más km de los que tiene apuntados el coche ("
                    + String.format("%,d", coche.getKilometros()).replace(',', '.')
                    + "). Pon primero los km que marca hoy.");
        }
        PlanTareaEntity fila = repositorio.findByCocheMatriculaAndClave(coche.getMatricula(), clave)
                .orElseGet(() -> {
                    PlanTareaEntity nueva = new PlanTareaEntity();
                    nueva.setCoche(coche);
                    nueva.setClave(clave);
                    return nueva;
                });
        fila.setActiva(datos.isActiva());
        fila.setCadaKm(datos.getCadaKm());
        fila.setCadaMeses(datos.getCadaMeses());
        fila.setUltimoKm(datos.getUltimoKm());
        fila.setUltimaFecha(datos.getUltimaFecha());
        repositorio.save(fila);
        return dto(tarea, fila, coche, mantenimientoService.listarMantenimientos(coche.getMatricula()),
                neumaticoService.listarNeumaticos(coche.getMatricula()), hoy);
    }

    @Transactional
    public void borrarDeCoche(String matricula) {
        repositorio.borrarDeCoche(matricula);
    }

    private PlanTareaDto dto(PlanMantenimiento.Tarea t, PlanTareaEntity ajuste, CocheEntity coche,
                             List<MantenimientoEntity> mants, List<NeumaticoEntity> neums, LocalDate hoy) {
        boolean activa = ajuste == null || ajuste.isActiva();
        Integer cadaKm = ajuste == null ? t.cadaKm() : ajuste.getCadaKm();
        Integer cadaMeses = ajuste == null ? t.cadaMeses() : ajuste.getCadaMeses();
        Integer manualKm = ajuste == null ? null : ajuste.getUltimoKm();
        LocalDate manualFecha = ajuste == null ? null : ajuste.getUltimaFecha();
        PlanMantenimiento.Estado e = PlanMantenimiento.calcular(cadaKm, cadaMeses,
                PlanMantenimiento.hechosDe(t, mants, neums), manualKm, manualFecha, coche.getKilometros(), hoy);
        return PlanTareaDto.builder()
                .clave(t.clave()).nombre(t.nombre()).explica(t.explica())
                .activa(activa).cadaKm(cadaKm).cadaMeses(cadaMeses)
                .recomendadoKm(t.cadaKm()).recomendadoMeses(t.cadaMeses())
                .cambiada(!activa || !Objects.equals(cadaKm, t.cadaKm()) || !Objects.equals(cadaMeses, t.cadaMeses()))
                .ultimoKm(e.ultimoKm())
                .ultimaFecha(e.ultimaFecha() != null ? e.ultimaFecha().toString() : null)
                .ultimaDesde(e.ultimaDesde()).ultimaDescripcion(e.ultimaDescripcion())
                .manualKm(manualKm).manualFecha(manualFecha != null ? manualFecha.toString() : null)
                .kmObjetivo(e.kmObjetivo()).kmRestantes(e.kmRestantes())
                .fechaObjetivo(e.fechaObjetivo() != null ? e.fechaObjetivo().toString() : null)
                .diasRestantes(e.diasRestantes())
                .urgencia(activa ? e.urgencia() : null)
                .vence(activa ? e.vence() : null)
                .build();
    }
}

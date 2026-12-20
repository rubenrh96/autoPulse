package com.mantenimiento.springItv.services;

import com.mantenimiento.springItv.dto.MantenimientoDto;
import com.mantenimiento.springItv.dto.NotaTallerRequestDto;
import com.mantenimiento.springItv.dto.RecogerVisitaRequestDto;
import com.mantenimiento.springItv.dto.VisitaTallerDto;
import com.mantenimiento.springItv.dto.VisitaTallerRequestDto;
import com.mantenimiento.springItv.entities.CategoriaEntity;
import com.mantenimiento.springItv.entities.CocheEntity;
import com.mantenimiento.springItv.entities.MantenimientoEntity;
import com.mantenimiento.springItv.entities.NotaTallerEntity;
import com.mantenimiento.springItv.entities.VisitaTallerEntity;
import com.mantenimiento.springItv.entities.VisitaTallerEntity.Estado;
import com.mantenimiento.springItv.exception.ErrorApi;
import com.mantenimiento.springItv.repositories.CategoriaRepository;
import com.mantenimiento.springItv.repositories.CocheRepository;
import com.mantenimiento.springItv.repositories.MantenimientoRepository;
import com.mantenimiento.springItv.repositories.VisitaTallerRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Date;
import java.text.SimpleDateFormat;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Visitas al taller. Las reglas:
 * - Un coche solo puede tener una visita abierta (en el taller o listo para recoger).
 * - Las novedades se apuntan mientras está abierta; si traen importe, ese es el presupuesto nuevo.
 * - Al recogerlo, cada trabajo se guarda como un mantenimiento normal (cuenta en gastos y en los
 *   avisos de aceite) con la fecha y los km de la recogida, y la visita queda cerrada.
 * - Borrar una visita no borra los mantenimientos que creó: son gastos reales.
 */
@Service
@Transactional
public class VisitaTallerService {

    /** El servidor está fuera de España: la hora de las novedades se toma en hora de Madrid. */
    static final ZoneId ZONA = ZoneId.of("Europe/Madrid");
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm");
    private static final DateTimeFormatter DIA = DateTimeFormatter.ofPattern("d/M/yyyy");

    @Autowired
    private VisitaTallerRepository visitaRepository;

    @Autowired
    private CocheRepository cocheRepository;

    @Autowired
    private CategoriaRepository categoriaRepository;

    @Autowired
    private MantenimientoRepository mantenimientoRepository;

    @Autowired
    private MantenimientoService mantenimientoService;

    // ---- Lo que usa el controlador: siempre con el usuario, para comprobar que es suyo. ----

    @Transactional(readOnly = true)
    public List<VisitaTallerDto> listarDeCoche(String matricula, Long usuarioId) {
        cochePropio(matricula, usuarioId);
        return visitaRepository.findByCocheMatriculaOrderByFechaEntradaDescIdVisitaDesc(matricula)
                .stream().map(this::aDto).collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<VisitaTallerDto> abiertasDeUsuario(Long usuarioId) {
        return visitaRepository.abiertasDeUsuario(usuarioId).stream().map(this::aDto).collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public VisitaTallerDto obtener(Integer id, Long usuarioId) {
        return aDto(propia(id, usuarioId));
    }

    public VisitaTallerDto abrir(String matricula, Long usuarioId, VisitaTallerRequestDto datos) {
        CocheEntity coche = cochePropio(matricula, usuarioId);
        if (visitaRepository.existsByCocheMatriculaAndEstadoNot(matricula, Estado.RECOGIDO)) {
            throw new ErrorApi(HttpStatus.CONFLICT, "El " + coche.getModelo()
                    + " ya está en el taller. Recógelo antes de abrir otra visita.");
        }
        VisitaTallerEntity v = new VisitaTallerEntity();
        v.setCoche(coche);
        v.setEstado(Estado.EN_TALLER);
        copiarDatos(v, datos);
        if (v.getKmEntrada() == null) v.setKmEntrada(coche.getKilometros());
        else cocheRepository.actualizarKilometraje(matricula, v.getKmEntrada());
        return aDto(visitaRepository.save(v));
    }

    public VisitaTallerDto actualizar(Integer id, Long usuarioId, VisitaTallerRequestDto datos) {
        VisitaTallerEntity v = propia(id, usuarioId);
        exigirAbierta(v);
        copiarDatos(v, datos);
        if (v.getKmEntrada() == null) v.setKmEntrada(v.getCoche().getKilometros());
        if (datos.getEstado() != null) v.setEstado(Estado.valueOf(datos.getEstado()));
        return aDto(visitaRepository.save(v));
    }

    public VisitaTallerDto anadirNota(Integer id, Long usuarioId, NotaTallerRequestDto datos) {
        VisitaTallerEntity v = propia(id, usuarioId);
        exigirAbierta(v);
        NotaTallerEntity nota = new NotaTallerEntity();
        nota.setVisita(v);
        nota.setFecha(LocalDateTime.now(ZONA).truncatedTo(ChronoUnit.MINUTES));
        nota.setTexto(datos.getTexto().trim());
        nota.setImporte(datos.getImporte());
        v.getNotas().add(nota);
        if (datos.getImporte() != null) v.setPresupuesto(datos.getImporte());
        visitaRepository.saveAndFlush(v);
        return aDto(v);
    }

    public VisitaTallerDto borrarNota(Integer id, Integer idNota, Long usuarioId) {
        VisitaTallerEntity v = propia(id, usuarioId);
        if (!v.getNotas().removeIf(n -> n.getIdNota().equals(idNota))) {
            throw new ErrorApi(HttpStatus.NOT_FOUND, "No encontramos esa novedad.");
        }
        visitaRepository.saveAndFlush(v);
        return aDto(v);
    }

    public VisitaTallerDto recoger(Integer id, Long usuarioId, RecogerVisitaRequestDto datos) {
        VisitaTallerEntity v = propia(id, usuarioId);
        exigirAbierta(v);
        LocalDate salida = fecha(datos.getFechaSalida(), "el día de recogida");
        if (salida.isBefore(v.getFechaEntrada())) {
            throw new ErrorApi(HttpStatus.BAD_REQUEST, "No puedes recogerlo antes del día en que lo dejaste.");
        }
        int km = datos.getKm() != null ? datos.getKm()
                : v.getKmEntrada() != null ? v.getKmEntrada() : v.getCoche().getKilometros();
        if (v.getKmEntrada() != null && km < v.getKmEntrada()) {
            throw new ErrorApi(HttpStatus.BAD_REQUEST, "Los km al recogerlo no pueden ser menos que al dejarlo ("
                    + v.getKmEntrada() + ").");
        }
        // Primero se comprueban todos los tipos: si uno no existe no se guarda ninguno.
        List<CategoriaEntity> categorias = datos.getTrabajos().stream()
                .map(t -> categoriaRepository.findById(t.getIdCategoria())
                        .orElseThrow(() -> new ErrorApi(HttpStatus.BAD_REQUEST, "Ese tipo de trabajo no existe.")))
                .collect(Collectors.toList());

        double total = 0;
        for (int i = 0; i < datos.getTrabajos().size(); i++) {
            RecogerVisitaRequestDto.Trabajo t = datos.getTrabajos().get(i);
            MantenimientoEntity m = new MantenimientoEntity();
            m.setCoche(v.getCoche());
            m.setDescripcion(t.getDescripcion().trim());
            m.setPrecio(t.getPrecio());
            m.setFecha(Date.valueOf(salida));
            m.setKmMantenimiento(km);
            m.setPagado(datos.isPagado());
            m.setCategoria(categorias.get(i));
            // Guarda el mantenimiento y sube los km del coche si son más (como al apuntarlo a mano).
            v.getIdsMantenimiento().add(mantenimientoService.guardarMantenimiento(m).getIdFactura());
            total += t.getPrecio();
        }

        v.setFechaSalida(salida);
        v.setImporteFinal(Math.round(total * 100) / 100.0);
        v.setEstado(Estado.RECOGIDO);
        return aDto(visitaRepository.save(v));
    }

    /** Borra la visita y sus novedades. Los mantenimientos que creó se quedan: son gastos reales. */
    public void borrar(Integer id, Long usuarioId) {
        visitaRepository.delete(propia(id, usuarioId));
    }

    /** La visita, si existe y es de un coche de este usuario. Si no, 404 (no se dice si existe). */
    private VisitaTallerEntity propia(Integer id, Long usuarioId) {
        return visitaRepository.findById(id)
                .filter(v -> esDe(v.getCoche(), usuarioId))
                .orElseThrow(() -> new ErrorApi(HttpStatus.NOT_FOUND, "No encontramos esa visita al taller."));
    }

    private CocheEntity cochePropio(String matricula, Long usuarioId) {
        return cocheRepository.findById(matricula)
                .filter(c -> esDe(c, usuarioId))
                .orElseThrow(() -> new ErrorApi(HttpStatus.NOT_FOUND, "No encontramos ese coche."));
    }

    private static boolean esDe(CocheEntity coche, Long usuarioId) {
        return coche.getUsuario() != null && coche.getUsuario().getId().equals(usuarioId);
    }

    private VisitaTallerDto aDto(VisitaTallerEntity v) {
        VisitaTallerDto dto = new VisitaTallerDto();
        dto.setIdVisita(v.getIdVisita());
        dto.setMatricula(v.getCoche().getMatricula());
        dto.setTaller(v.getTaller());
        dto.setTelefono(v.getTelefono());
        dto.setFechaEntrada(texto(v.getFechaEntrada()));
        dto.setKmEntrada(v.getKmEntrada());
        dto.setMotivo(v.getMotivo());
        dto.setFechaPrevista(texto(v.getFechaPrevista()));
        dto.setPresupuesto(v.getPresupuesto());
        dto.setEstado(v.getEstado().name());
        dto.setFechaSalida(texto(v.getFechaSalida()));
        dto.setImporteFinal(v.getImporteFinal());
        dto.setNotas(v.getNotas().stream().map(n -> {
            VisitaTallerDto.NotaTallerDto nd = new VisitaTallerDto.NotaTallerDto();
            nd.setIdNota(n.getIdNota());
            nd.setFecha(n.getFecha().format(HORA));
            nd.setTexto(n.getTexto());
            nd.setImporte(n.getImporte());
            return nd;
        }).collect(Collectors.toList()));
        if (!v.getIdsMantenimiento().isEmpty()) {
            dto.setTrabajos(mantenimientoRepository.findAllById(v.getIdsMantenimiento()).stream()
                    .sorted(Comparator.comparingInt(MantenimientoEntity::getIdFactura))
                    .map(VisitaTallerService::mantenimientoADto)
                    .collect(Collectors.toList()));
        }
        return dto;
    }

    private static MantenimientoDto mantenimientoADto(MantenimientoEntity m) {
        MantenimientoDto d = new MantenimientoDto();
        d.setIdFactura(m.getIdFactura());
        d.setDescripcion(m.getDescripcion());
        d.setPrecio(m.getPrecio());
        d.setKmMantenimiento(m.getKmMantenimiento());
        d.setPagado(m.isPagado());
        d.setMatricula(m.getCoche() != null ? m.getCoche().getMatricula() : null);
        if (m.getFecha() != null) d.setFecha(new SimpleDateFormat("yyyy-MM-dd").format(m.getFecha()));
        if (m.getCategoria() != null) {
            d.setIdCategoria(m.getCategoria().getIdCategoria());
            d.setCategoria(m.getCategoria().getDescripcion());
        }
        return d;
    }

    private void copiarDatos(VisitaTallerEntity v, VisitaTallerRequestDto d) {
        LocalDate entrada = fecha(d.getFechaEntrada(), "el día en que lo dejas");
        LocalDate prevista = d.getFechaPrevista() == null || d.getFechaPrevista().isBlank()
                ? null : fecha(d.getFechaPrevista(), "el día previsto");
        if (prevista != null && prevista.isBefore(entrada)) {
            throw new ErrorApi(HttpStatus.BAD_REQUEST, "El día previsto no puede ser antes del día en que lo dejas.");
        }
        v.setTaller(limpio(d.getTaller()));
        v.setTelefono(limpio(d.getTelefono()));
        v.setFechaEntrada(entrada);
        v.setKmEntrada(d.getKmEntrada());
        v.setMotivo(d.getMotivo().trim());
        v.setFechaPrevista(prevista);
        v.setPresupuesto(d.getPresupuesto());
    }

    private static void exigirAbierta(VisitaTallerEntity v) {
        if (!v.estaAbierta()) {
            throw new ErrorApi(HttpStatus.CONFLICT, "Esta visita ya está cerrada: el coche se recogió el "
                    + v.getFechaSalida().format(DIA) + ".");
        }
    }

    private static LocalDate fecha(String texto, String que) {
        try {
            return LocalDate.parse(texto);
        } catch (DateTimeParseException | NullPointerException e) {
            throw new ErrorApi(HttpStatus.BAD_REQUEST, "No entendemos " + que + ": usa el formato año-mes-día.");
        }
    }

    private static String texto(LocalDate f) {
        return f == null ? null : f.toString();
    }

    private static String limpio(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}

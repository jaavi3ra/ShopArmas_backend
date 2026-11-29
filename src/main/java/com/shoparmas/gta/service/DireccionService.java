package com.shoparmas.gta.service;

import com.shoparmas.gta.DTO.DireccionSolicitud;
import com.shoparmas.gta.model.Comuna;
import jakarta.validation.Validator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import com.shoparmas.gta.repository.ComunaRepository;
import com.shoparmas.gta.repository.UsuarioRepository;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.transaction.annotation.Transactional;
import com.shoparmas.gta.DTO.DireccionDTO;
import com.shoparmas.gta.model.Direccion;
import com.shoparmas.gta.repository.DireccionRepository;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
public class DireccionService {
    @Autowired 
    private DireccionRepository direccionRepository;

    @Autowired
    private UsuarioRepository usuarioRepository;
    @Autowired
    private ComunaRepository comunaRepository;

    @Autowired
    private Validator validator;

    public static final class SolicitudInvalida extends RuntimeException {
        private final Map<String, String> campos;

        private SolicitudInvalida(Map<String, String> campos) {
            super("Revisa los campos de la dirección.");
            this.campos = Map.copyOf(campos);
        }

        public Map<String, String> campos() {
            return campos;
        }
    }

    public Direccion buscarDireccion(Integer idDireccion) {
        log.info("Buscando dirección con ID: {}", idDireccion);
        return direccionRepository.findById(idDireccion)
                .orElseThrow(() -> new RuntimeException("Dirección no encontrada con ID: " + idDireccion));
    }

    private DireccionDTO convertirADTO(Direccion direccion) {
        DireccionDTO dto = new DireccionDTO();

        dto.setIdDireccion(direccion.getIdDireccion());
        dto.setIdUsuario(direccion.getUsuario().getIdUsuario());
        dto.setIdComuna(direccion.getComuna().getIdComuna());
        dto.setCalle(direccion.getCalle());
        dto.setNumero(direccion.getNumero());
        dto.setDepartamento(direccion.getDepartamento());
        dto.setCodigoPostal(direccion.getCodigoPostal());
        dto.setReferencia(direccion.getReferencia());

        return dto;
    }

    @Transactional(readOnly = true)
    public List<DireccionDTO> listarDirecciones(Integer idUsuario) {
        return direccionRepository.findAllByUsuario_IdUsuarioOrderByIdDireccionAsc(idUsuario)
                .stream().map(this::convertirADTO).toList();
    }

    @Transactional(readOnly = true)
    public DireccionDTO obtenerDireccionPorId(Integer idDireccion, Integer idUsuario) {
        return convertirADTO(buscarPropia(idDireccion, idUsuario));
    }

    @Transactional
    public DireccionDTO crearDireccion(DireccionSolicitud dto, Integer idUsuario) {
        validarPropietario(dto, idUsuario);
        validarCampos(dto, DireccionSolicitud.Creacion.class);
        Direccion direccion = new Direccion();
        direccion.setComuna(buscarComuna(dto.getIdComuna()));
        direccion.setUsuario(usuarioRepository.getReferenceById(idUsuario));
        copiarCampos(direccion, dto);
        return convertirADTO(direccionRepository.save(direccion));
    }

    @Transactional
    public DireccionDTO actualizarDireccion(Integer idDireccion, DireccionSolicitud dto, Integer idUsuario) {
        Direccion direccion = buscarPropia(idDireccion, idUsuario);
        validarPropietario(dto, idUsuario);
        validarCampos(dto);
        if (dto.getIdComuna() != null) {
            direccion.setComuna(buscarComuna(dto.getIdComuna()));
        }
        copiarCampos(direccion, dto);
        return convertirADTO(direccionRepository.save(direccion));
    }

    @Transactional
    public void eliminarDireccion(Integer idDireccion, Integer idUsuario) {
        direccionRepository.delete(buscarPropia(idDireccion, idUsuario));
    }

    private Direccion buscarPropia(Integer idDireccion, Integer idUsuario) {
        return direccionRepository.findByIdDireccionAndUsuario_IdUsuario(idDireccion, idUsuario)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Dirección no encontrada con ID: " + idDireccion));
    }

    private void validarPropietario(DireccionSolicitud dto, Integer idUsuario) {
        if (dto.getIdUsuario() != null && !idUsuario.equals(dto.getIdUsuario())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "El propietario debe ser el usuario autenticado");
        }
    }

    private Comuna buscarComuna(Integer idComuna) {
        if (idComuna == null || idComuna <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Se requiere un idComuna positivo");
        }
        return comunaRepository.findById(idComuna)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Comuna no encontrada"));
    }

    private void validarCampos(DireccionSolicitud solicitud, Class<?>... grupos) {
        Map<String, String> campos = new TreeMap<>();
        validator.validate(solicitud, grupos).forEach(violacion ->
                campos.put(violacion.getPropertyPath().toString(), violacion.getMessage()));
        if (!campos.isEmpty()) {
            throw new SolicitudInvalida(campos);
        }
    }

    private void copiarCampos(Direccion direccion, DireccionSolicitud dto) {
        direccion.setCalle(dto.getCalle());
        direccion.setNumero(dto.getNumero());
        if (dto.isDepartamentoPresente()) direccion.setDepartamento(opcional(dto.getDepartamento()));
        if (dto.isCodigoPostalPresente()) direccion.setCodigoPostal(opcional(dto.getCodigoPostal()));
        if (dto.isReferenciaPresente()) direccion.setReferencia(opcional(dto.getReferencia()));
    }

    private String opcional(String valor) {
        return valor == null || valor.isBlank() ? null : valor;
    }
}

package com.shoparmas.gta.testservice;

import com.shoparmas.gta.repository.ComunaRepository;
import com.shoparmas.gta.repository.UsuarioRepository;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import com.shoparmas.gta.DTO.DireccionDTO;
import com.shoparmas.gta.DTO.DireccionSolicitud;
import jakarta.validation.Validator;
import com.shoparmas.gta.model.Comuna;
import com.shoparmas.gta.model.Direccion;
import com.shoparmas.gta.model.Usuario;
import com.shoparmas.gta.repository.DireccionRepository;
import com.shoparmas.gta.service.DireccionService;

@ExtendWith(MockitoExtension.class)
class DireccionServiceTest {

    @Mock
    private DireccionRepository direccionRepository;

    @Mock
    private ComunaRepository comunaRepository;
    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private Validator validator;

    @InjectMocks
    private DireccionService service;

    @Test
    void obtenerDireccionPorId_DeberiaMapearEntidad() {
        // GIVEN
        Direccion entity = entidadExistente();
        when(direccionRepository.findByIdDireccionAndUsuario_IdUsuario(7, 21)).thenReturn(Optional.of(entity));

        // WHEN
        DireccionDTO resultado = service.obtenerDireccionPorId(7, 21);

        // THEN
        assertEquals(7, resultado.getIdDireccion());
        assertEquals("Los Pinos", resultado.getCalle());
        assertEquals(21, resultado.getIdUsuario());
        assertEquals(22, resultado.getIdComuna());
    }

    @Test
    void obtenerDireccionPorId_DeberiaFallarSiNoExiste() {
        // GIVEN
        when(direccionRepository.findByIdDireccionAndUsuario_IdUsuario(7, 21)).thenReturn(Optional.empty());

        // WHEN
        ResponseStatusException error = assertThrows(ResponseStatusException.class, () -> service.obtenerDireccionPorId(7, 21));

        // THEN
        assertEquals(HttpStatus.NOT_FOUND, error.getStatusCode());
    }

    @Test
    void eliminarDireccion_DeberiaEliminarEntidadExistente() {
        // GIVEN
        Direccion entity = entidadExistente();
        when(direccionRepository.findByIdDireccionAndUsuario_IdUsuario(7, 21)).thenReturn(Optional.of(entity));

        // WHEN
        service.eliminarDireccion(7, 21);

        // THEN
        verify(direccionRepository).delete(entity);
    }

    @Test
    void crearDireccion_DeberiaPropagarErrorDeIntegridad() {
        // GIVEN
        DireccionSolicitud solicitud = new DireccionSolicitud();
        solicitud.setCalle("Las Acacias");
        solicitud.setNumero("12B");
        solicitud.setIdComuna(22);
        when(comunaRepository.findById(22)).thenReturn(Optional.of(entidadExistente().getComuna()));
        DataIntegrityViolationException rechazo = new DataIntegrityViolationException("Restricción de integridad");
        when(direccionRepository.save(any(Direccion.class))).thenThrow(rechazo);

        // WHEN
        DataIntegrityViolationException error = assertThrows(DataIntegrityViolationException.class,
                () -> service.crearDireccion(solicitud, 21));

        // THEN
        assertSame(rechazo, error);
        verify(direccionRepository).save(any(Direccion.class));
    }

    @Test
    void actualizarDireccion_DeberiaGuardarCambios() {
        // GIVEN
        Direccion entity = entidadExistente();
        when(direccionRepository.findByIdDireccionAndUsuario_IdUsuario(7, 21)).thenReturn(Optional.of(entity));
        DireccionSolicitud solicitud = new DireccionSolicitud();
        solicitud.setCalle("Las Acacias");
        solicitud.setNumero("12B");
        when(direccionRepository.save(entity)).thenReturn(entity);

        // WHEN
        DireccionDTO resultado = service.actualizarDireccion(7, solicitud, 21);

        // THEN
        verify(direccionRepository).save(entity);
        assertEquals(7, resultado.getIdDireccion());
        assertEquals("Las Acacias", resultado.getCalle());
        assertEquals("12B", resultado.getNumero());
        assertEquals(22, resultado.getIdComuna());
    }

    private Direccion entidadExistente() {
        Direccion entity = new Direccion();
        entity.setIdDireccion(7);
        entity.setCalle("Los Pinos");
        Usuario usuario = new Usuario();
        usuario.setIdUsuario(21);
        entity.setUsuario(usuario);
        Comuna comuna = new Comuna();
        comuna.setIdComuna(22);
        entity.setComuna(comuna);
        return entity;
    }
}

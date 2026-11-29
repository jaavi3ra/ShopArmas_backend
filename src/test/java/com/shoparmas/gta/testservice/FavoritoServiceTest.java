package com.shoparmas.gta.testservice;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import com.shoparmas.gta.model.Producto;
import com.shoparmas.gta.model.Usuario;
import com.shoparmas.gta.repository.ProductoRepository;
import com.shoparmas.gta.repository.UsuarioRepository;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.shoparmas.gta.DTO.FavoritoDTO;
import com.shoparmas.gta.model.Favorito;
import com.shoparmas.gta.model.FavoritoID;
import com.shoparmas.gta.repository.FavoritoRepository;
import com.shoparmas.gta.service.FavoritoService;

@ExtendWith(MockitoExtension.class)
class FavoritoServiceTest {

    @Mock
    private FavoritoRepository favoritoRepository;

    @Mock
    private ProductoRepository productos;
    @Mock
    private UsuarioRepository usuarios;

    @InjectMocks
    private FavoritoService service;

    @Test
    void crearFavorito_DeberiaGuardarClaveCompuestaYFecha() {
        // GIVEN
        LocalDateTime fecha = LocalDateTime.of(2026, 1, 15, 12, 0);
        FavoritoDTO solicitud = new FavoritoDTO();
        solicitud.setIdProducto(21);
        solicitud.setFechaAgregado(fecha);
        Usuario propietario = new Usuario();
        propietario.setIdUsuario(7);
        Producto producto = new Producto();
        producto.setIdProducto(21);
        when(usuarios.getReferenceById(7)).thenReturn(propietario);
        when(productos.findById(21)).thenReturn(Optional.of(producto));
        when(favoritoRepository.save(any(Favorito.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // WHEN
        FavoritoDTO resultado = service.crearFavorito(solicitud, 7);

        // THEN
        ArgumentCaptor<Favorito> captor = ArgumentCaptor.forClass(Favorito.class);
        verify(favoritoRepository).save(captor.capture());
        assertEquals(new FavoritoID(7, 21), captor.getValue().getId());
        assertEquals(7, captor.getValue().getUsuario().getIdUsuario());
        assertEquals(21, captor.getValue().getProducto().getIdProducto());
        assertEquals(7, resultado.getIdUsuario());
        assertEquals(21, resultado.getIdProducto());
        assertEquals(fecha, resultado.getFechaAgregado());
    }

    @Test
    void obtenerFavoritoPorId_DeberiaMapearClaveCompuesta() {
        // GIVEN
        Favorito favorito = favoritoExistente();
        when(favoritoRepository.findByIdUsuarioAndIdProducto(7, 21)).thenReturn(Optional.of(favorito));

        // WHEN
        FavoritoDTO resultado = service.obtenerFavoritoPorId(7, 21, 7);

        // THEN
        assertEquals(7, resultado.getIdUsuario());
        assertEquals(21, resultado.getIdProducto());
    }

    @Test
    void obtenerFavoritoPorId_DeberiaFallarSiNoExiste() {
        // GIVEN
        when(favoritoRepository.findByIdUsuarioAndIdProducto(7, 21)).thenReturn(Optional.empty());

        // WHEN
        ResponseStatusException error = assertThrows(ResponseStatusException.class, () -> service.obtenerFavoritoPorId(7, 21, 7));

        // THEN
        assertEquals(HttpStatus.NOT_FOUND, error.getStatusCode());
    }

    @Test
    void eliminarFavorito_DeberiaEliminarLaCombinacionSolicitada() {
        // GIVEN
        Favorito favorito = favoritoExistente();
        when(favoritoRepository.findByIdUsuarioAndIdProducto(7, 21)).thenReturn(Optional.of(favorito));

        // WHEN
        service.eliminarFavorito(7, 21, 7);

        // THEN
        verify(favoritoRepository).delete(favorito);
    }

    @Test
    void noConsultaNiEliminaFavoritosAjenos() {
        var lectura = assertThrows(ResponseStatusException.class, () -> service.obtenerFavoritoPorId(8, 21, 7));
        var eliminacion = assertThrows(ResponseStatusException.class, () -> service.eliminarFavorito(8, 21, 7));
        assertEquals(HttpStatus.FORBIDDEN, lectura.getStatusCode());
        assertEquals(HttpStatus.FORBIDDEN, eliminacion.getStatusCode());
        verifyNoInteractions(favoritoRepository);
    }

    private Favorito favoritoExistente() {
        Favorito favorito = new Favorito();
        favorito.setId(new FavoritoID(7, 21));
        return favorito;
    }
}

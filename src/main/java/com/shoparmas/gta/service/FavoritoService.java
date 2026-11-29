package com.shoparmas.gta.service;

import java.util.List;
import com.shoparmas.gta.repository.UsuarioRepository;
import com.shoparmas.gta.repository.ProductoRepository;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.transaction.annotation.Transactional;
import com.shoparmas.gta.DTO.FavoritoDTO;
import com.shoparmas.gta.model.Favorito;
import com.shoparmas.gta.model.FavoritoID;
import com.shoparmas.gta.repository.FavoritoRepository;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
public class FavoritoService {
    @Autowired
    private FavoritoRepository favoritoRepository;
    @Autowired
    private UsuarioRepository usuarioRepository;
    @Autowired
    private ProductoRepository productoRepository;

    private Favorito buscarFavorito(Integer idUsuario, Integer idProducto) {
        log.info("Buscando favorito con ID de usuario: {} y ID de producto: {}", idUsuario, idProducto);
        return favoritoRepository.findByIdUsuarioAndIdProducto(idUsuario, idProducto)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Favorito no encontrado con ID de usuario: " + idUsuario + " y ID de producto: " + idProducto));
    }

    private FavoritoDTO convertirADTO(Favorito favorito) {
        FavoritoDTO dto = new FavoritoDTO();

        dto.setIdUsuario(favorito.getId().getIdUsuario());
        dto.setIdProducto(favorito.getId().getIdProducto());
        dto.setFechaAgregado(favorito.getFechaAgregado());

        return dto;
    }


    @Transactional(readOnly = true)
    public List<FavoritoDTO> listarFavoritos(Integer usuarioAutenticado) {
        return favoritoRepository.findAllById_IdUsuario(usuarioAutenticado)
                .stream().map(this::convertirADTO).toList();
    }

    @Transactional(readOnly = true)
    public FavoritoDTO obtenerFavoritoPorId(Integer idUsuario, Integer idProducto, Integer usuarioAutenticado) {
        validarPropietario(idUsuario, usuarioAutenticado);
        return convertirADTO(buscarFavorito(usuarioAutenticado, idProducto));
    }

    @Transactional
    public FavoritoDTO crearFavorito(FavoritoDTO dto, Integer usuarioAutenticado) {
        validarPropietario(dto.getIdUsuario(), usuarioAutenticado);
        Integer idProducto = dto.getIdProducto();
        if (idProducto == null || idProducto <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Se requiere un idProducto positivo");
        }

        Favorito favorito = new Favorito();
        favorito.setId(new FavoritoID(usuarioAutenticado, idProducto));
        favorito.setUsuario(usuarioRepository.getReferenceById(usuarioAutenticado));
        favorito.setProducto(productoRepository.findById(idProducto)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Producto no encontrado")));
        favorito.setFechaAgregado(dto.getFechaAgregado());
        return convertirADTO(favoritoRepository.save(favorito));
    }

    @Transactional
    public void eliminarFavorito(Integer idUsuario, Integer idProducto, Integer usuarioAutenticado) {
        validarPropietario(idUsuario, usuarioAutenticado);
        favoritoRepository.delete(buscarFavorito(usuarioAutenticado, idProducto));
    }

    private void validarPropietario(Integer idUsuario, Integer usuarioAutenticado) {
        if (idUsuario != null && !usuarioAutenticado.equals(idUsuario)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "El propietario debe ser el usuario autenticado");
        }
    }
}

package com.shoparmas.gta.controller;

import org.springframework.hateoas.CollectionModel;
import com.shoparmas.gta.security.UsuarioPrincipal;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.shoparmas.gta.DTO.FavoritoDTO;
import com.shoparmas.gta.assembler.FavoritoAssembler;
import com.shoparmas.gta.service.FavoritoService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@Tag(name = "Favoritos", description = "Gestión de productos favoritos por usuario")
@RestController("FavoritoControllerV1")
@RequestMapping("/api/v1/favorito")
public class FavoritoController {

    @Autowired
    private FavoritoService favoritoService;

    @Autowired
    private FavoritoAssembler assembler;

    @Operation(summary = "Listar mis favoritos")
    @GetMapping(produces = MediaTypes.HAL_JSON_VALUE)
    public ResponseEntity<CollectionModel<EntityModel<FavoritoDTO>>> listarFavoritos(
            @AuthenticationPrincipal UsuarioPrincipal principal) {
        var favoritos = favoritoService.listarFavoritos(principal.perfil().idUsuario());
        return ResponseEntity.ok(assembler.toCollectionModel(favoritos));
    }

    @Operation(summary = "Obtener favorito por usuario y producto")
    @GetMapping(value = "/usuario/{idUsuario}/producto/{idProducto}", produces = MediaTypes.HAL_JSON_VALUE)
    public ResponseEntity<EntityModel<FavoritoDTO>> obtenerFavorito(@PathVariable Integer idUsuario,
            @PathVariable Integer idProducto,
            @AuthenticationPrincipal UsuarioPrincipal principal) {
        FavoritoDTO favoritoDTO = favoritoService.obtenerFavoritoPorId(idUsuario, idProducto, principal.perfil().idUsuario());
        return ResponseEntity.ok(assembler.toModel(favoritoDTO));
    }

    @Operation(summary = "Agregar producto a favoritos")
    @PostMapping(produces = MediaTypes.HAL_JSON_VALUE)
    public ResponseEntity<EntityModel<FavoritoDTO>> agregarFavorito(@Valid @RequestBody FavoritoDTO favoritoDTO,
            @AuthenticationPrincipal UsuarioPrincipal principal) {
        FavoritoDTO creado = favoritoService.crearFavorito(favoritoDTO, principal.perfil().idUsuario());
        return ResponseEntity.ok(assembler.toModel(creado));
    }

    @Operation(summary = "Eliminar producto de favoritos")
    @DeleteMapping(value = "/usuario/{idUsuario}/producto/{idProducto}")
    public ResponseEntity<Void> eliminarFavorito(@PathVariable Integer idUsuario,
            @PathVariable Integer idProducto,
            @AuthenticationPrincipal UsuarioPrincipal principal) {
        favoritoService.eliminarFavorito(idUsuario, idProducto, principal.perfil().idUsuario());
        return ResponseEntity.noContent().build();
    }
}

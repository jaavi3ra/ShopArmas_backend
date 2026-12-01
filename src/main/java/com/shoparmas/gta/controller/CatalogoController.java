package com.shoparmas.gta.controller;

import org.springframework.web.server.ResponseStatusException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.hateoas.CollectionModel;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.shoparmas.gta.DTO.ProductoDTO;
import com.shoparmas.gta.assembler.CatalogoAssembler;
import com.shoparmas.gta.service.ProductoService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@Tag(name = "Catálogo", description = "Gestión del catálogo de productos")
@RestController("CatalogoControllerV1")
@RequestMapping("/api/v1/catalogo")
public class CatalogoController {

    @Autowired
    private ProductoService productoService;

    @Autowired
    private CatalogoAssembler assembler;

    @Operation(summary = "Listar todos los productos del catálogo")
    @GetMapping(produces = { MediaTypes.HAL_JSON_VALUE, MediaType.APPLICATION_JSON_VALUE })
    public ResponseEntity<CollectionModel<EntityModel<ProductoDTO>>> listarProductosCatalogo() {
        return ResponseEntity.ok(assembler.toCollectionModel(productoService.listarProductosActivos()));
    }

    @Operation(summary = "Obtener producto del catálogo por ID")
    @GetMapping(value = "/{idProducto}", produces = { MediaTypes.HAL_JSON_VALUE, MediaType.APPLICATION_JSON_VALUE })
    public ResponseEntity<EntityModel<ProductoDTO>> obtenerProductoCatalogo(@PathVariable Integer idProducto) {
        return productoService.obtenerProductoActivoPorId(idProducto)
                .map(assembler::toModel)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @Operation(summary = "Agregar producto al catálogo")
    @PostMapping(produces = MediaTypes.HAL_JSON_VALUE)
    public ResponseEntity<EntityModel<ProductoDTO>> agregarProductoCatalogo(@Valid @RequestBody ProductoDTO productoDTO) {
        try {
            ProductoDTO guardado = productoService.crearProducto(productoDTO);
            return ResponseEntity.ok(assembler.toModel(guardado));
        } catch (ResponseStatusException e) {
            throw e;
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().build();
        }
    }

    @Operation(summary = "Editar producto del catálogo")
    @PutMapping(value = "/editar-catalogo/{idProducto}", produces = MediaTypes.HAL_JSON_VALUE)
    public ResponseEntity<EntityModel<ProductoDTO>> editarProductoCatalogo(@PathVariable Integer idProducto,
            @Valid @RequestBody ProductoDTO productoDTO) {
        try {
            ProductoDTO actualizado = productoService.actualizarProducto(idProducto, productoDTO);
            return ResponseEntity.ok(assembler.toModel(actualizado));
        } catch (ResponseStatusException e) {
            throw e;
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().build();
        }
    }
}

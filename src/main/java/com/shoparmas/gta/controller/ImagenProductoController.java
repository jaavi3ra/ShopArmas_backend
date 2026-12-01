package com.shoparmas.gta.controller;

import org.springframework.web.server.ResponseStatusException;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.hateoas.CollectionModel;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.shoparmas.gta.DTO.ImagenProductoDTO;
import com.shoparmas.gta.assembler.ImagenProductoAssembler;
import com.shoparmas.gta.service.ImagenProductoService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@Tag(name = "Imágenes de Producto", description = "Gestión de imágenes de productos")
@RestController("ImagenProductoControllerV1")
@RequestMapping("/api/v1/imagen-producto")
public class ImagenProductoController {

    @Autowired
    private ImagenProductoService imagenProductoService;

    @Autowired
    private ImagenProductoAssembler assembler;

    @GetMapping(value = "/producto/{idProducto}", produces = MediaTypes.HAL_JSON_VALUE)
    public CollectionModel<EntityModel<ImagenProductoDTO>> listarImagenProducto(@PathVariable Integer idProducto) {
        return assembler.toCollectionModel(imagenProductoService.listarImagenProducto(idProducto));
    }

    @Operation(summary = "Obtener imagen de producto por ID")
    @GetMapping(value = "/{idImagen}", produces = MediaTypes.HAL_JSON_VALUE)
    public ResponseEntity<EntityModel<ImagenProductoDTO>> obtenerImagenProductoPorId(@PathVariable Integer idImagen) {
        try {
            ImagenProductoDTO imagenProductoDTO = imagenProductoService.obtenerImagenProductoPorId(idImagen);
            return ResponseEntity.ok(assembler.toModel(imagenProductoDTO));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().build();
        }
    }

    @PostMapping(value = "/archivo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE,
            produces = { MediaTypes.HAL_JSON_VALUE, MediaType.APPLICATION_JSON_VALUE })
    public ResponseEntity<?> subirArchivo(@RequestParam("idProducto") Integer idProducto,
            @RequestParam(value = "idImagen", required = false) Integer idImagen,
            @RequestParam(value = "imagenPrincipal", defaultValue = "false") boolean imagenPrincipal,
            @RequestParam("archivo") MultipartFile archivo) {
        try {
            return ResponseEntity.ok(assembler.toModel(imagenProductoService.subirArchivo(idProducto, idImagen, imagenPrincipal, archivo)));
        } catch (ResponseStatusException e) {
            var problema = org.springframework.http.ProblemDetail.forStatusAndDetail(e.getStatusCode(), e.getReason());
            problema.setProperty("codigo", "CARGA_IMAGEN");
            return ResponseEntity.status(e.getStatusCode()).contentType(MediaType.APPLICATION_PROBLEM_JSON).body(problema);
        }
    }

    @GetMapping(value = "/archivo/{nombre}", produces = "image/bmp")
    public ResponseEntity<Resource> obtenerArchivo(@PathVariable String nombre) {
        return ResponseEntity.ok().contentType(MediaType.parseMediaType("image/bmp"))
                .body(imagenProductoService.obtenerArchivo(nombre));
    }

    @Operation(summary = "Crear nueva imagen de producto")
    @PostMapping(produces = MediaTypes.HAL_JSON_VALUE)
    public ResponseEntity<EntityModel<ImagenProductoDTO>> crearImagenProducto(
            @Valid @RequestBody ImagenProductoDTO imagenProductoDTO) {
        try {
            ImagenProductoDTO creada = imagenProductoService.crearImagenProducto(imagenProductoDTO);
            return ResponseEntity.ok(assembler.toModel(creada));
        } catch (ResponseStatusException e) {
            throw e;
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().build();
        }
    }

    @Operation(summary = "Editar imagen de producto existente")
    @PutMapping(value = "/editar-imagen/{idImagen}", produces = MediaTypes.HAL_JSON_VALUE)
    public ResponseEntity<EntityModel<ImagenProductoDTO>> editarImagenProducto(@PathVariable Integer idImagen,
            @Valid @RequestBody ImagenProductoDTO imagenProductoDTO) {
        try {
            ImagenProductoDTO actualizada = imagenProductoService.actualizarImagenProducto(idImagen, imagenProductoDTO);
            return ResponseEntity.ok(assembler.toModel(actualizada));
        } catch (ResponseStatusException e) {
            throw e;
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().build();
        }
    }

    @Operation(summary = "Eliminar imagen de producto por ID")
    @DeleteMapping(value = "/eliminar/{idImagen}")
    public ResponseEntity<Void> eliminarImagenProducto(@PathVariable Integer idImagen) {
        try {
            imagenProductoService.eliminarImagenProducto(idImagen);
            return ResponseEntity.noContent().build();
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().build();
        }
    }
}

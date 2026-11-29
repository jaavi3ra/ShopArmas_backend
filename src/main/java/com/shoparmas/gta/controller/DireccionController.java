package com.shoparmas.gta.controller;

import com.shoparmas.gta.security.UsuarioPrincipal;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.hateoas.CollectionModel;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.shoparmas.gta.DTO.DireccionDTO;
import com.shoparmas.gta.assembler.DireccionAssembler;
import com.shoparmas.gta.service.DireccionService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.shoparmas.gta.DTO.DireccionSolicitud;
import com.shoparmas.gta.service.DireccionService.SolicitudInvalida;

@Tag(name = "Direcciones", description = "Gestión de direcciones de envío")
@RestController("DireccionControllerV1")
@RequestMapping("/api/v1/direccion")
public class DireccionController {

    @Autowired
    private DireccionService direccionService;

    @Autowired
    private DireccionAssembler assembler;

    @Operation(summary = "Listar mis direcciones")
    @GetMapping(produces = MediaTypes.HAL_JSON_VALUE)
    public ResponseEntity<CollectionModel<EntityModel<DireccionDTO>>> listarDirecciones(
            @AuthenticationPrincipal UsuarioPrincipal principal) {
        var direcciones = direccionService.listarDirecciones(principal.perfil().idUsuario());
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(assembler.toCollectionModel(direcciones));
    }

    @Operation(summary = "Obtener dirección por ID")
    @GetMapping(value = "/{idDireccion}", produces = MediaTypes.HAL_JSON_VALUE)
    public ResponseEntity<EntityModel<DireccionDTO>> obtenerDireccionPorId(@PathVariable Integer idDireccion,
            @AuthenticationPrincipal UsuarioPrincipal principal) {
        DireccionDTO direccionDTO = direccionService.obtenerDireccionPorId(idDireccion, principal.perfil().idUsuario());
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(assembler.toModel(direccionDTO));
    }

    @Operation(summary = "Crear nueva dirección")
    @PostMapping(produces = MediaTypes.HAL_JSON_VALUE)
    public ResponseEntity<EntityModel<DireccionDTO>> crearDireccion(@RequestBody DireccionSolicitud direccionDTO,
            @AuthenticationPrincipal UsuarioPrincipal principal) {
        DireccionDTO creada = direccionService.crearDireccion(direccionDTO, principal.perfil().idUsuario());
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(assembler.toModel(creada));
    }

    @Operation(summary = "Editar dirección existente")
    @PutMapping(value = "/editar-direccion/{idDireccion}", produces = MediaTypes.HAL_JSON_VALUE)
    public ResponseEntity<EntityModel<DireccionDTO>> editarDireccion(@PathVariable Integer idDireccion,
            @RequestBody DireccionSolicitud direccionDTO,
            @AuthenticationPrincipal UsuarioPrincipal principal) {
        DireccionDTO actualizada = direccionService.actualizarDireccion(idDireccion, direccionDTO, principal.perfil().idUsuario());
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(assembler.toModel(actualizada));
    }

    @Operation(summary = "Eliminar dirección por ID")
    @DeleteMapping(value = "/eliminar/{idDireccion}")
    public ResponseEntity<Void> eliminarDireccion(@PathVariable Integer idDireccion,
            @AuthenticationPrincipal UsuarioPrincipal principal) {
        direccionService.eliminarDireccion(idDireccion, principal.perfil().idUsuario());
        return ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build();
    }

    @ExceptionHandler(SolicitudInvalida.class)
    public ResponseEntity<ProblemDetail> solicitudInvalida(SolicitudInvalida error) {
        var problema = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, error.getMessage());
        problema.setProperty("campos", error.campos());
        return ResponseEntity.badRequest().cacheControl(CacheControl.noStore()).body(problema);
    }
}

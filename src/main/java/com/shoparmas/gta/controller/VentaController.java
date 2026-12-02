package com.shoparmas.gta.controller;

import com.shoparmas.gta.security.UsuarioPrincipal;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.hateoas.CollectionModel;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.shoparmas.gta.DTO.VentaDTO;
import com.shoparmas.gta.dto.VentaDetalleDTO;
import com.shoparmas.gta.dto.VentaHistorialDTO;
import com.shoparmas.gta.assembler.VentaAssembler;
import com.shoparmas.gta.service.VentaService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@Tag(name = "Ventas", description = "Gestión de ventas")
@RestController("VentaControllerV1")
@RequestMapping("/api/v1")
@SecurityScheme(name = "bearerAuth", type = SecuritySchemeType.HTTP, scheme = "bearer", bearerFormat = "JWT")
public class VentaController {

    @Autowired
    private VentaService ventaService;

    @Autowired
    private VentaAssembler assembler;

    @Operation(summary = "Listar mis compras")
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Historial de compras"),
        @ApiResponse(responseCode = "401", description = "Autenticación requerida"),
        @ApiResponse(responseCode = "403", description = "Rol sin acceso")
    })
    @GetMapping(value = "/ventas/mis-compras", produces = MediaTypes.HAL_JSON_VALUE)
    public ResponseEntity<CollectionModel<EntityModel<VentaHistorialDTO>>> listarMisVentas(
            @AuthenticationPrincipal UsuarioPrincipal principal) {
        var ventas = ventaService.listarMisVentas(principal.perfil().idUsuario());
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(assembler.toCollectionModel(ventas));
    }

    @Operation(summary = "Obtener el detalle de una compra propia")
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Detalle de la compra"),
        @ApiResponse(responseCode = "401", description = "Autenticación requerida"),
        @ApiResponse(responseCode = "403", description = "Rol sin acceso"),
        @ApiResponse(responseCode = "404", description = "Compra no encontrada para la cuenta")
    })
    @GetMapping(value = "/ventas/{idVenta}", produces = MediaTypes.HAL_JSON_VALUE)
    public ResponseEntity<EntityModel<VentaDetalleDTO>> obtenerDetalleMiVenta(@PathVariable Integer idVenta,
            @AuthenticationPrincipal UsuarioPrincipal principal) {
        var venta = ventaService.obtenerDetalleMiVenta(principal.perfil().idUsuario(), idVenta);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(assembler.toDetalleModel(venta));
    }

    @Operation(summary = "Obtener venta por ID")
    @GetMapping(value = "/venta/{idVenta}", produces = MediaTypes.HAL_JSON_VALUE)
    public ResponseEntity<EntityModel<VentaDTO>> obtenerVentaPorId(@PathVariable Integer idVenta,
            @AuthenticationPrincipal UsuarioPrincipal principal) {
        VentaDTO ventaDTO = ventaService.obtenerVentaPorId(idVenta, principal.perfil().idUsuario());
        return ResponseEntity.ok(assembler.toModel(ventaDTO));
    }

    @Operation(summary = "Crear nueva venta")
    @PostMapping(value = "/venta", produces = MediaTypes.HAL_JSON_VALUE)
    public ResponseEntity<EntityModel<VentaDTO>> crearVenta(@Valid @RequestBody VentaDTO ventaDTO) {
        try {
            VentaDTO creada = ventaService.crearVenta(ventaDTO);
            return ResponseEntity.ok(assembler.toModel(creada));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().build();
        }
    }

    @Operation(summary = "Editar venta existente")
    @PutMapping(value = "/venta/editar-venta/{idVenta}", produces = MediaTypes.HAL_JSON_VALUE)
    public ResponseEntity<EntityModel<VentaDTO>> editarVenta(@PathVariable Integer idVenta,
            @Valid @RequestBody VentaDTO ventaDTO) {
        try {
            VentaDTO actualizada = ventaService.actualizarVenta(idVenta, ventaDTO);
            return ResponseEntity.ok(assembler.toModel(actualizada));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().build();
        }
    }

    @Operation(summary = "Eliminar venta por ID")
    @DeleteMapping(value = "/venta/eliminar/{idVenta}")
    public ResponseEntity<Void> eliminarVenta(@PathVariable Integer idVenta) {
        try {
            ventaService.eliminarVenta(idVenta);
            return ResponseEntity.noContent().build();
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().build();
        }
    }
}

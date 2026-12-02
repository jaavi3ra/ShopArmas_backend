package com.shoparmas.gta.assembler;

import org.springframework.hateoas.CollectionModel;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.Link;
import org.springframework.hateoas.server.RepresentationModelAssembler;
import org.springframework.stereotype.Component;

import com.shoparmas.gta.DTO.VentaDTO;
import com.shoparmas.gta.dto.VentaDetalleDTO;
import com.shoparmas.gta.dto.VentaHistorialDTO;
import com.shoparmas.gta.controller.VentaController;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.*;

@Component
public class VentaAssembler implements RepresentationModelAssembler<VentaHistorialDTO, EntityModel<VentaHistorialDTO>> {

    @Override
    public EntityModel<VentaHistorialDTO> toModel(VentaHistorialDTO venta) {
        return EntityModel.of(venta, enlaceDetalle(venta.idVenta()), enlaceListado().withRel("mis-compras"));
    }

    @Override
    public CollectionModel<EntityModel<VentaHistorialDTO>> toCollectionModel(
            Iterable<? extends VentaHistorialDTO> ventas) {
        return RepresentationModelAssembler.super.toCollectionModel(ventas)
                .withFallbackType(EntityModel.class, VentaHistorialDTO.class)
                .add(enlaceListado());
    }

    public EntityModel<VentaDetalleDTO> toDetalleModel(VentaDetalleDTO venta) {
        return EntityModel.of(venta, enlaceDetalle(venta.idVenta()), enlaceListado().withRel("mis-compras"));
    }

    private Link enlaceDetalle(Integer idVenta) {
        return linkTo(methodOn(VentaController.class).obtenerDetalleMiVenta(idVenta, null)).withSelfRel();
    }

    private Link enlaceListado() {
        return linkTo(methodOn(VentaController.class).listarMisVentas(null)).withSelfRel();
    }

    public EntityModel<VentaDTO> toModel(VentaDTO entity) {
        return EntityModel.of(entity,
                linkTo(methodOn(VentaController.class).obtenerVentaPorId(entity.getIdVenta(), null)).withSelfRel()
        );
    }
}

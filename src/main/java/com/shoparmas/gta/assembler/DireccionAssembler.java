package com.shoparmas.gta.assembler;

import org.springframework.hateoas.CollectionModel;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.server.RepresentationModelAssembler;
import org.springframework.stereotype.Component;

import com.shoparmas.gta.DTO.DireccionDTO;
import com.shoparmas.gta.controller.DireccionController;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.*;

@Component
public class DireccionAssembler implements RepresentationModelAssembler<DireccionDTO, EntityModel<DireccionDTO>> {

    @Override
    public CollectionModel<EntityModel<DireccionDTO>> toCollectionModel(Iterable<? extends DireccionDTO> direcciones) {
        return RepresentationModelAssembler.super.toCollectionModel(direcciones)
                .withFallbackType(EntityModel.class, DireccionDTO.class)
                .add(linkTo(methodOn(DireccionController.class).listarDirecciones(null)).withSelfRel());
    }

    @Override
    public EntityModel<DireccionDTO> toModel(DireccionDTO entity) {
        return EntityModel.of(entity,
                linkTo(methodOn(DireccionController.class).obtenerDireccionPorId(entity.getIdDireccion(), null)).withSelfRel(),
                linkTo(methodOn(DireccionController.class).editarDireccion(entity.getIdDireccion(), null, null)).withRel("editar-direccion"),
                linkTo(methodOn(DireccionController.class).eliminarDireccion(entity.getIdDireccion(), null)).withRel("eliminar")
        );
    }
}

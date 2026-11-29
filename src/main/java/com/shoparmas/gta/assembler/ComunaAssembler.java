package com.shoparmas.gta.assembler;

import org.springframework.hateoas.CollectionModel;
import org.springframework.hateoas.EntityModel;
import java.util.List;
import org.springframework.hateoas.server.RepresentationModelAssembler;
import org.springframework.stereotype.Component;

import com.shoparmas.gta.DTO.ComunaDTO;
import com.shoparmas.gta.controller.ComunaController;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.*;

@Component
public class ComunaAssembler implements RepresentationModelAssembler<ComunaDTO, EntityModel<ComunaDTO>> {

    public CollectionModel<EntityModel<ComunaDTO>> toCatalogo(List<ComunaDTO> comunas) {
        var recursos = comunas.stream().map(comuna -> EntityModel.of(comuna)).toList();
        return CollectionModel.of(recursos)
                .withFallbackType(EntityModel.class, ComunaDTO.class)
                .add(linkTo(methodOn(ComunaController.class).listarComunas()).withSelfRel());
    }

    @Override
    public EntityModel<ComunaDTO> toModel(ComunaDTO entity) {
        return EntityModel.of(entity,
                linkTo(methodOn(ComunaController.class).obtenerComunaPorId(entity.getIdComuna())).withSelfRel(),
                linkTo(methodOn(ComunaController.class).editarComuna(entity.getIdComuna(), entity)).withRel("editar-comuna"),
                linkTo(methodOn(ComunaController.class).eliminarComuna(entity.getIdComuna())).withRel("eliminar")
        );
    }
}

package com.shoparmas.gta.DTO;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import jakarta.validation.groups.Default;
import lombok.Getter;
import lombok.Setter;

@Getter
public class DireccionSolicitud {

    public interface Creacion extends Default {}

    @Setter
    private Integer idUsuario;

    @Setter
    @NotNull(groups = Creacion.class)
    @Positive
    private Integer idComuna;

    @Setter
    @NotBlank
    @Size(max = 150)
    private String calle;

    @Setter
    @NotBlank
    @Size(max = 20)
    private String numero;

    @Size(max = 50)
    private String departamento;

    @Size(max = 15)
    private String codigoPostal;

    @Size(max = 255)
    private String referencia;

    @JsonIgnore
    private boolean departamentoPresente;
    @JsonIgnore
    private boolean codigoPostalPresente;
    @JsonIgnore
    private boolean referenciaPresente;

    public void setDepartamento(String valor) {
        departamentoPresente = true;
        departamento = valor;
    }

    public void setCodigoPostal(String valor) {
        codigoPostalPresente = true;
        codigoPostal = valor;
    }

    public void setReferencia(String valor) {
        referenciaPresente = true;
        referencia = valor;
    }
}

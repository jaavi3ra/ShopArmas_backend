package com.shoparmas.gta.security;

import com.shoparmas.gta.DTO.PerfilRespuesta;
import com.shoparmas.gta.model.Usuario;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

public record UsuarioPrincipal(PerfilRespuesta perfil) {
    public static UsuarioPrincipal desde(Usuario usuario) {
        return new UsuarioPrincipal(new PerfilRespuesta(
                usuario.getIdUsuario(), usuario.getNombreUsuario(), usuario.getCorreo(),
                usuario.getRol().getNombreRol(), usuario.getSaldo(), usuario.getPuntosRp()));
    }

    public SimpleGrantedAuthority autoridad() {
        return switch (perfil.rol()) {
            case "Administrador" -> new SimpleGrantedAuthority("ROLE_ADMINISTRADOR");
            case "Usuario" -> new SimpleGrantedAuthority("ROLE_USUARIO");
            default -> throw new IllegalArgumentException("Rol de usuario no reconocido");
        };
    }

    @Override
    public String toString() {
        return perfil.idUsuario().toString();
    }
}

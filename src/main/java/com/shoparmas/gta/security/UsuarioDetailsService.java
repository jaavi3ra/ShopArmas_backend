package com.shoparmas.gta.security;

import java.util.Optional;

import com.shoparmas.gta.model.Usuario;
import com.shoparmas.gta.repository.UsuarioRepository;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class UsuarioDetailsService {
    private final UsuarioRepository usuarios;
    private final PasswordEncoder encoder;
    private final String hashDeComparacion;

    public UsuarioDetailsService(UsuarioRepository usuarios, PasswordEncoder encoder) {
        this.usuarios = usuarios;
        this.encoder = encoder;
        this.hashDeComparacion = encoder.encode(java.util.UUID.randomUUID().toString());
    }

    public UsuarioPrincipal autenticar(String correo, String contrasena) {
        Optional<Usuario> usuario = usuarios.findByCorreo(correo);
        String hash = usuario.map(Usuario::getContrasenaHash).orElse(hashDeComparacion);
        boolean reconocido = hash.startsWith("{pbkdf2@SpringSecurity_v5_8}");
        boolean coincide;
        try {
            coincide = encoder.matches(contrasena, reconocido ? hash : hashDeComparacion);
        } catch (IllegalArgumentException e) {
            throw new BadCredentialsException("Credenciales inválidas");
        }

        if (usuario.isEmpty() || !reconocido || !coincide || !Boolean.TRUE.equals(usuario.get().getActivo())) {
            throw new BadCredentialsException("Credenciales inválidas");
        }
        return UsuarioPrincipal.desde(usuario.get());
    }

    public Optional<UsuarioPrincipal> buscarActivo(Integer id) {
        return usuarios.findWithRolByIdUsuario(id)
                .filter(usuario -> Boolean.TRUE.equals(usuario.getActivo()))
                .map(UsuarioPrincipal::desde);
    }
}

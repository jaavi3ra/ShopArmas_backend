package com.shoparmas.gta.security;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import com.shoparmas.gta.DTO.LoginRespuesta;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

@Service
public class JwtService {
    private final JwtEncoder encoder;
    private final String issuer;
    private final String audience;
    private final Duration ttl;

    public JwtService(JwtEncoder encoder, @Value("${shoparmas.jwt.issuer}") String issuer,
            @Value("${shoparmas.jwt.audience}") String audience,
            @Value("${shoparmas.jwt.access-ttl}") String ttl) {
        this.encoder = encoder;
        this.issuer = issuer;
        this.audience = audience;
        this.ttl = org.springframework.boot.convert.DurationStyle.detectAndParse(ttl);
        if (this.ttl.toSeconds() <= 0 || issuer.isBlank() || audience.isBlank()) {
            throw new IllegalArgumentException("Configuración JWT inválida");
        }
    }

    public LoginRespuesta emitir(UsuarioPrincipal usuario) {
        Instant ahora = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject(usuario.perfil().idUsuario().toString())
                .issuer(issuer)
                .audience(List.of(audience))
                .issuedAt(ahora)
                .expiresAt(ahora.plus(ttl))
                .claim("rol", usuario.perfil().rol())
                .build();
        String token = encoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
        return new LoginRespuesta(token, "Bearer", ttl.toSeconds());
    }
}

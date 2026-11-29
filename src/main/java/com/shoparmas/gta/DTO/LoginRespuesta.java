package com.shoparmas.gta.DTO;

public record LoginRespuesta(String accessToken, String tokenType, long expiresIn) {
    @Override
    public String toString() {
        return "LoginRespuesta";
    }
}

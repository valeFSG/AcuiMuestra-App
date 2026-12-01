package com.acuimuestra.backend.model;

import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(name = "tokens_push")
public class TokenPush {

    @Id
    @Column(length = 512)
    private String token;

    @Column(nullable = false, length = 40)
    private String usuario;

    @Column(nullable = false)
    private Instant actualizado;

    protected TokenPush() {}

    public TokenPush(String token, String usuario) {
        this.token = token;
        asignar(usuario);
    }

    public void asignar(String usuario) {
        this.usuario = usuario;
        this.actualizado = Instant.now();
    }

    public String getToken() { return token; }
    public String getUsuario() { return usuario; }
    public Instant getActualizado() { return actualizado; }
}

package com.edufinance.backend.model;

import jakarta.persistence.*;

@Entity
@Table(name = "fotos_perfil")
public class FotoPerfil {

    @Id
    @Column(name = "perfil_id")
    private Long perfilId;

    @Column(name = "tipo", nullable = false, length = 20)
    private String tipo;

    @Column(name = "dados", nullable = false)
    private byte[] dados;

    public FotoPerfil() {
    }

    public FotoPerfil(Long perfilId, String tipo, byte[] dados) {
        this.perfilId = perfilId;
        this.tipo = tipo;
        this.dados = dados;
    }

    public Long getPerfilId() {
        return perfilId;
    }

    public String getTipo() {
        return tipo;
    }

    public byte[] getDados() {
        return dados;
    }
}

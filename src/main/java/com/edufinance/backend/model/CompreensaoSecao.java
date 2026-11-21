package com.edufinance.backend.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "compreensao_secoes", uniqueConstraints = @UniqueConstraint(columnNames = {"usuario_id", "secao"}))
public class CompreensaoSecao {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "usuario_id", nullable = false)
    private Long usuarioId;

    @Column(nullable = false, length = 30)
    private String secao;

    // Nulo quando a IA estava fora do ar e não deu nota
    private Integer nota;

    @Column(name = "concluida_em")
    private LocalDateTime concluidaEm;

    public Long getId() { return id; }
    public Long getUsuarioId() { return usuarioId; }
    public void setUsuarioId(Long usuarioId) { this.usuarioId = usuarioId; }
    public String getSecao() { return secao; }
    public void setSecao(String secao) { this.secao = secao; }
    public Integer getNota() { return nota; }
    public void setNota(Integer nota) { this.nota = nota; }
    public LocalDateTime getConcluidaEm() { return concluidaEm; }
    public void setConcluidaEm(LocalDateTime concluidaEm) { this.concluidaEm = concluidaEm; }
}

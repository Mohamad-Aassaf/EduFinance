package com.edufinance.backend.repository;

import com.edufinance.backend.model.CompreensaoSecao;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CompreensaoSecaoRepository extends JpaRepository<CompreensaoSecao, Long> {
    List<CompreensaoSecao> findByUsuarioId(Long usuarioId);

    Optional<CompreensaoSecao> findByUsuarioIdAndSecao(Long usuarioId, String secao);
}

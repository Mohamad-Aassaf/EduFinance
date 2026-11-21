package com.edufinance.backend.controller;

import com.edufinance.backend.service.CompreensaoService;
import com.edufinance.backend.service.RegraNegocioException;
import com.edufinance.backend.service.UsuarioAtualService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/compreensao")
public class CompreensaoController {

    private final CompreensaoService compreensaoService;
    private final UsuarioAtualService usuarioAtual;

    public CompreensaoController(CompreensaoService compreensaoService, UsuarioAtualService usuarioAtual) {
        this.compreensaoService = compreensaoService;
        this.usuarioAtual = usuarioAtual;
    }

    @GetMapping
    public List<Map<String, Object>> listar() {
        return compreensaoService.listar(usuarioAtual.exigir());
    }

    @PostMapping("/{secao}/responder")
    public Map<String, Object> responder(@PathVariable String secao, @RequestBody Map<String, String> corpo) {
        String resposta = corpo.getOrDefault("resposta", "").trim();
        if (resposta.length() < 10) {
            throw new RegraNegocioException(HttpStatus.BAD_REQUEST, "Escreva pelo menos uma frase com as suas palavras.");
        }
        if (resposta.length() > 1500) {
            throw new RegraNegocioException(HttpStatus.BAD_REQUEST, "A resposta pode ter no máximo 1500 caracteres.");
        }
        return compreensaoService.responder(usuarioAtual.exigir(), secao, resposta);
    }
}

package com.edufinance.backend.controller;

import com.edufinance.backend.model.Pergunta;
import com.edufinance.backend.repository.PerguntaRepository;
import com.edufinance.backend.service.RegraNegocioException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/perguntas")
@CrossOrigin(origins = "*")
public class PerguntaController {

    @Autowired
    private PerguntaRepository perguntaRepository;

    @GetMapping("/licao/{licaoId}")
    public List<Pergunta> getPerguntasPorLicao(@PathVariable Long licaoId) {
        return perguntaRepository.findByLicaoId(licaoId);
    }

    @PostMapping("/{perguntaId}/responder")
    public ResponseEntity<Map<String, Object>> responder(@PathVariable Long perguntaId,
                                                         @RequestBody Map<String, Object> payload) {
        Pergunta pergunta = perguntaRepository.findById(perguntaId)
                .orElseThrow(() -> new RegraNegocioException(HttpStatus.NOT_FOUND, "Pergunta não encontrada."));
        int opcao = lerOpcao(payload.get("opcao"));

        boolean correto = pergunta.getRespostaCorreta() == opcao;
        Map<String, Object> resposta = new HashMap<>();
        resposta.put("correto", correto);
        if (correto) {
            resposta.put("respostaCorreta", pergunta.getRespostaCorreta());
            resposta.put("explicacao", pergunta.getExplicacao());
        }
        return ResponseEntity.ok(resposta);
    }

    static int lerOpcao(Object valor) {
        try {
            int opcao = Integer.parseInt(String.valueOf(valor));
            if (opcao >= 1 && opcao <= 4) return opcao;
        } catch (NumberFormatException ignored) {
        }
        throw new RegraNegocioException(HttpStatus.BAD_REQUEST, "Escolha uma alternativa de A a D.");
    }
}

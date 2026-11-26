package com.edufinance.backend.controller;

import com.edufinance.backend.model.ChatMessage;
import com.edufinance.backend.model.ChatSession;
import com.edufinance.backend.model.Perfil;
import com.edufinance.backend.service.FinBotService;
import com.edufinance.backend.service.ReflexaoVendaService;
import com.edufinance.backend.service.UsuarioAtualService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/finbot")
public class FinBotController {

    @Autowired
    private FinBotService finBotService;

    @Autowired
    private ReflexaoVendaService reflexaoVendaService;

    @Autowired
    private UsuarioAtualService usuarioAtual;

    @PostMapping("/reflexao-venda")
    public ResponseEntity<Map<String, Object>> reflexaoVenda(@RequestBody Map<String, Object> body) {
        return ResponseEntity.ok(reflexaoVendaService.refletir(body));
    }

    @GetMapping("/models")
    public ResponseEntity<List<Map<String, Object>>> getModels() {
        return ResponseEntity.ok(finBotService.getAvailableModels());
    }

    @GetMapping("/config")
    public ResponseEntity<Map<String, Object>> getConfig() {
        return ResponseEntity.ok(finBotService.getPublicConfig());
    }

    @PostMapping("/admin/login")
    public ResponseEntity<Map<String, Object>> adminLogin() {
        usuarioAtual.exigirAdmin();
        return ResponseEntity.ok(finBotService.getConfig());
    }

    @PostMapping("/config")
    public ResponseEntity<Map<String, Object>> updateConfig(@RequestBody Map<String, String> body) {
        usuarioAtual.exigirAdmin();
        return ResponseEntity.ok(finBotService.updateConfig(body));
    }

    @PostMapping("/admin/test")
    public ResponseEntity<Map<String, Object>> adminTest(@RequestBody Map<String, String> body) {
        usuarioAtual.exigirAdmin();
        String modo = body.getOrDefault("activeHostMode", "custom");
        return ResponseEntity.ok(finBotService.testarServidor(body.get("url"), modo));
    }

    @GetMapping("/status")
    public ResponseEntity<Map<String, Object>> checkStatus() {
        return ResponseEntity.ok(finBotService.checkStatus());
    }

    /** Resposta inteira de uma vez. Com "temporary": true, nada é salvo no histórico. */
    @PostMapping("/chat")
    public ResponseEntity<Map<String, Object>> chat(@RequestBody Map<String, Object> body) {
        return ResponseEntity.ok(finBotService.chat(preparar(body)));
    }

    /** Resposta em pedaços (Server-Sent Events), conforme o modelo vai gerando. */
    @PostMapping(value = "/chat/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter chatStream(@RequestBody Map<String, Object> body) {
        // Prepara antes de abrir o stream: sessão inválida ou mensagem vazia viram erro HTTP comum
        FinBotService.Preparo preparo = preparar(body);
        SseEmitter emitter = new SseEmitter(6L * 60 * 1000);
        finBotService.chatStream(preparo, emitter);
        return emitter;
    }

    private FinBotService.Preparo preparar(Map<String, Object> body) {
        Perfil perfil = usuarioAtual.exigir();
        Object sessao = body.get("sessionId");
        Long sessionId = sessao != null ? Long.valueOf(sessao.toString()) : null;
        return finBotService.preparar(perfil, sessionId,
                (String) body.get("model"),
                (String) body.get("message"),
                (String) body.get("mode"),
                Boolean.TRUE.equals(body.get("regenerate")),
                Boolean.TRUE.equals(body.get("temporary")));
    }

    @PostMapping("/messages/{messageId}/feedback")
    public ResponseEntity<ChatMessage> feedback(@PathVariable Long messageId, @RequestBody Map<String, Object> body) {
        Object valor = body.get("value");
        Integer nota = valor == null ? null : Integer.valueOf(valor.toString());
        return ResponseEntity.ok(finBotService.avaliar(messageId, usuarioAtual.exigir().getId(), nota));
    }

    @GetMapping("/knowledge")
    public ResponseEntity<List<Map<String, Object>>> getKnowledgeSources() {
        return ResponseEntity.ok(finBotService.getKnowledgeSources());
    }

    @GetMapping("/history")
    public ResponseEntity<List<ChatSession>> getHistory() {
        return ResponseEntity.ok(finBotService.getSessionsForUser(usuarioAtual.exigir().getId()));
    }

    @GetMapping("/history/{sessionId}/messages")
    public ResponseEntity<List<ChatMessage>> getSessionMessages(@PathVariable Long sessionId) {
        return ResponseEntity.ok(finBotService.getMessagesForSession(sessionId, usuarioAtual.exigir().getId()));
    }

    @DeleteMapping("/history/{sessionId}")
    public ResponseEntity<Void> deleteSession(@PathVariable Long sessionId) {
        finBotService.deleteSession(sessionId, usuarioAtual.exigir().getId());
        return ResponseEntity.noContent().build();
    }
}

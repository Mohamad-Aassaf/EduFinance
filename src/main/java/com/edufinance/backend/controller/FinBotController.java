package com.edufinance.backend.controller;

import com.edufinance.backend.config.JwtUtil;
import com.edufinance.backend.model.ChatMessage;
import com.edufinance.backend.model.ChatSession;
import com.edufinance.backend.model.Perfil;
import com.edufinance.backend.repository.PerfilRepository;
import com.edufinance.backend.service.FinBotService;
import com.edufinance.backend.service.ReflexaoVendaService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/finbot")
public class FinBotController {

    @Autowired
    private FinBotService finBotService;

    @Autowired
    private JwtUtil jwtUtil;

    @Autowired
    private PerfilRepository perfilRepository;

    @Autowired
    private ReflexaoVendaService reflexaoVendaService;

    @Autowired
    private com.edufinance.backend.service.UsuarioAtualService usuarioAtual;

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

    @PostMapping("/chat")
    public ResponseEntity<Map<String, Object>> chat(
            @RequestBody Map<String, Object> body,
            HttpServletRequest request) {

        Long userId = getUserIdFromRequest(request);

        Long sessionId = body.containsKey("sessionId") && body.get("sessionId") != null
                ? Long.valueOf(body.get("sessionId").toString())
                : null;
        String model   = (String) body.get("model");
        String message = (String) body.get("message");
        String mode    = (String) body.get("mode");

        if (message == null || message.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "Mensagem não pode estar vazia."));
        }

        Map<String, Object> result = finBotService.chat(userId, sessionId, model, message, mode);
        return ResponseEntity.ok(result);
    }

    @GetMapping("/knowledge")
    public ResponseEntity<List<Map<String, Object>>> getKnowledgeSources() {
        return ResponseEntity.ok(finBotService.getKnowledgeSources());
    }

    @GetMapping("/history")
    public ResponseEntity<List<ChatSession>> getHistory(HttpServletRequest request) {
        Long userId = getUserIdFromRequest(request);
        return ResponseEntity.ok(finBotService.getSessionsForUser(userId));
    }

    @GetMapping("/history/{sessionId}/messages")
    public ResponseEntity<List<ChatMessage>> getSessionMessages(
            @PathVariable Long sessionId) {
        return ResponseEntity.ok(finBotService.getMessagesForSession(sessionId));
    }

    @DeleteMapping("/history/{sessionId}")
    public ResponseEntity<Void> deleteSession(@PathVariable Long sessionId) {
        finBotService.deleteSession(sessionId);
        return ResponseEntity.noContent().build();
    }

    private Long getUserIdFromRequest(HttpServletRequest request) {
        String header = request.getHeader("Authorization");
        if (header == null || !header.startsWith("Bearer ")) {
            throw new RuntimeException("Token JWT ausente ou inválido");
        }
        String token = header.substring(7);
        String email = jwtUtil.extrairEmail(token);
        Perfil perfil = perfilRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("Usuário não encontrado: " + email));
        return perfil.getId();
    }
}

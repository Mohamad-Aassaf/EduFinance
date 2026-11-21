package com.edufinance.backend.controller;

import com.edufinance.backend.model.Licao;
import com.edufinance.backend.model.Perfil;
import com.edufinance.backend.model.Medalha;
import com.edufinance.backend.model.Pergunta;
import com.edufinance.backend.model.ProgressoUsuario;
import com.edufinance.backend.repository.PerguntaRepository;
import com.edufinance.backend.service.RegraNegocioException;
import com.edufinance.backend.service.UsuarioAtualService;
import org.springframework.http.HttpStatus;
import com.edufinance.backend.service.OfensivaService;
import com.edufinance.backend.repository.LicaoRepository;
import com.edufinance.backend.repository.PerfilRepository;
import com.edufinance.backend.repository.MedalhaRepository;
import com.edufinance.backend.repository.ProgressoUsuarioRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@RestController
@RequestMapping("/api/licoes")
@CrossOrigin(origins = "*")
public class LicaoController {

    @Autowired
    private LicaoRepository licaoRepository;

    @Autowired
    private ProgressoUsuarioRepository progressoUsuarioRepository;

    @Autowired
    private PerfilRepository perfilRepository;

    @Autowired
    private MedalhaRepository medalhaRepository;

    @Autowired
    private OfensivaService ofensivaService;

    @Autowired
    private PerguntaRepository perguntaRepository;

    @Autowired
    private UsuarioAtualService usuarioAtual;

    @Autowired
    private com.edufinance.backend.service.DesbloqueioService desbloqueioService;

    @GetMapping
    public List<Licao> getAllLicoes() {
        return licaoRepository.findAll();
    }

    @GetMapping("/modulos")
    public List<String> getModulos() {
        List<Licao> todasLicoes = licaoRepository.findAll();
        List<String> modulos = new ArrayList<>();
        for (Licao licao : todasLicoes) {
            if (!modulos.contains(licao.getModulo())) {
                modulos.add(licao.getModulo());
            }
        }
        return modulos;
    }

    @GetMapping("/modulo/{modulo}")
    public List<Licao> getLicoesPorModulo(@PathVariable String modulo) {
        return licaoRepository.findByModulo(modulo);
    }

    @GetMapping("/{id}")
    public ResponseEntity<Licao> getLicao(@PathVariable Long id) {
        Optional<Licao> licaoOpt = licaoRepository.findById(id);
        if (licaoOpt.isPresent()) {
            return ResponseEntity.ok(licaoOpt.get());
        } else {
            return ResponseEntity.notFound().build();
        }
    }

    @GetMapping("/usuario/{usuarioId}/progresso")
    public List<ProgressoUsuario> getProgressoUsuario(@PathVariable Long usuarioId) {
        return progressoUsuarioRepository.findByUsuarioId(usuarioId);
    }

    @PostMapping("/{id}/concluir")
    public ResponseEntity<?> concluirLicao(@PathVariable Long id,
                                           @RequestBody(required = false) Map<String, Object> payload) {
        Licao licao = licaoRepository.findById(id)
                .orElseThrow(() -> new RegraNegocioException(HttpStatus.NOT_FOUND, "Lição não encontrada."));
        exigirQuizCorreto(licao.getId(), payload);
        Perfil perfil = ofensivaService.registrarAcesso(usuarioAtual.exigir());
        java.util.Set<String> liberadosAntes = desbloqueioService.liberados(perfil);

        Optional<ProgressoUsuario> progressoOpt = progressoUsuarioRepository.findByUsuarioIdAndLicaoId(perfil.getId(), licao.getId());
        // Refazer aula concluída não rende XP de novo
        boolean primeiraConclusao = progressoOpt.isEmpty() || !progressoOpt.get().isConcluido();
        if (progressoOpt.isEmpty()) {
            ProgressoUsuario progresso = new ProgressoUsuario();
            progresso.setUsuarioId(perfil.getId());
            progresso.setLicaoId(licao.getId());
            progresso.setConcluido(true);
            progresso.setConcluidoEm(LocalDateTime.now());
            progressoUsuarioRepository.save(progresso);
        } else {
            ProgressoUsuario progresso = progressoOpt.get();
            if (!progresso.isConcluido()) {
                progresso.setConcluido(true);
                progresso.setConcluidoEm(LocalDateTime.now());
                progressoUsuarioRepository.save(progresso);
            }
        }

        int xpGanho = primeiraConclusao ? 20 : 0;
        if (primeiraConclusao) {
            int novoXp = perfil.getXp() + xpGanho;
            perfil.setXp(novoXp);
            perfil.setNivel((novoXp / 100) + 1);
            perfilRepository.save(perfil);
        }

        List<String> medalhasDesbloqueadas = new ArrayList<>();
        long totalConcluidas = progressoUsuarioRepository.countByUsuarioIdAndConcluidoTrue(perfil.getId());

        if (totalConcluidas >= 1) {
            desbloquearMedalha(perfil.getId(), "Primeira Aula", medalhasDesbloqueadas);
        }
        if (totalConcluidas >= 5) {
            desbloquearMedalha(perfil.getId(), "Mestre das Finanças", medalhasDesbloqueadas);
        }
        if (perfil.getXp() >= 100) {
            desbloquearMedalha(perfil.getId(), "Investidor Bronze", medalhasDesbloqueadas);
        }

        Map<String, Object> response = new HashMap<>();
        response.put("xpGanho", xpGanho);
        response.put("xpAtual", perfil.getXp());
        response.put("nivelAtual", perfil.getNivel());
        response.put("medalhasDesbloqueadas", medalhasDesbloqueadas);
        response.put("perfil", perfil);
        java.util.Set<String> novos = new java.util.LinkedHashSet<>(desbloqueioService.liberados(perfil));
        novos.removeAll(liberadosAntes);
        response.put("desbloqueados", desbloqueioService.nomes(novos));

        return ResponseEntity.ok(response);
    }

    private void exigirQuizCorreto(Long licaoId, Map<String, Object> payload) {
        Object bruto = payload == null ? null : payload.get("respostas");
        Map<?, ?> respostas = bruto instanceof Map<?, ?> m ? m : Map.of();
        for (Pergunta pergunta : perguntaRepository.findByLicaoId(licaoId)) {
            Object escolhida = respostas.get(String.valueOf(pergunta.getId()));
            if (escolhida == null || PerguntaController.lerOpcao(escolhida) != pergunta.getRespostaCorreta()) {
                throw new RegraNegocioException(HttpStatus.BAD_REQUEST, "Acerte todas as perguntas do quiz para concluir a aula.");
            }
        }
    }

    private void desbloquearMedalha(Long usuarioId, String tipoMedalha, List<String> recemDesbloqueadas) {
        Optional<Medalha> medalhaOpt = medalhaRepository.findByUsuarioIdAndTipoMedalha(usuarioId, tipoMedalha);
        if (medalhaOpt.isEmpty()) {
            Medalha medalha = new Medalha();
            medalha.setUsuarioId(usuarioId);
            medalha.setTipoMedalha(tipoMedalha);
            medalhaRepository.save(medalha);
            recemDesbloqueadas.add(tipoMedalha);
        }
    }
}

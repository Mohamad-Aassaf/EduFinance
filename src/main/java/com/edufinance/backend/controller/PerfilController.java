package com.edufinance.backend.controller;

import com.edufinance.backend.model.FotoPerfil;
import com.edufinance.backend.model.Perfil;
import com.edufinance.backend.repository.FotoPerfilRepository;
import com.edufinance.backend.model.Medalha;
import com.edufinance.backend.service.OfensivaService;
import com.edufinance.backend.repository.PerfilRepository;
import com.edufinance.backend.repository.MedalhaRepository;
import com.edufinance.backend.dto.RankingDtos.DadosLocalizacao;
import com.edufinance.backend.service.RegraNegocioException;
import com.edufinance.backend.service.UsuarioAtualService;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.Set;
import java.util.Map;
import java.util.Optional;

@RestController
@RequestMapping("/api/perfis")
@CrossOrigin(origins = "*")
public class PerfilController {

    @Autowired
    private PerfilRepository perfilRepository;

    @Autowired
    private MedalhaRepository medalhaRepository;

    @Autowired
    private OfensivaService ofensivaService;

    @Autowired
    private UsuarioAtualService usuarioAtual;

    @Autowired
    private FotoPerfilRepository fotoPerfilRepository;

    private static final Set<String> TIPOS_FOTO = Set.of("image/jpeg", "image/png", "image/webp");
    private static final int TAMANHO_MAXIMO_FOTO = 512 * 1024;

    @PutMapping("/me/foto")
    public ResponseEntity<Perfil> atualizarFoto(@RequestBody Map<String, String> request) {
        Perfil perfil = usuarioAtual.exigir();
        String imagem = request.get("imagem");
        if (imagem == null || !imagem.startsWith("data:") || !imagem.contains(";base64,")) {
            throw new RegraNegocioException(HttpStatus.BAD_REQUEST, "Envie a foto como imagem JPG, PNG ou WEBP.");
        }

        String tipo = imagem.substring(5, imagem.indexOf(';'));
        if (!TIPOS_FOTO.contains(tipo)) {
            throw new RegraNegocioException(HttpStatus.BAD_REQUEST, "Formato de imagem não aceito. Use JPG, PNG ou WEBP.");
        }
        byte[] dados;
        try {
            dados = Base64.getDecoder().decode(imagem.substring(imagem.indexOf(',') + 1));
        } catch (IllegalArgumentException e) {
            throw new RegraNegocioException(HttpStatus.BAD_REQUEST, "Não foi possível ler a imagem enviada.");
        }
        if (dados.length == 0 || dados.length > TAMANHO_MAXIMO_FOTO) {
            throw new RegraNegocioException(HttpStatus.BAD_REQUEST, "A foto deve ter no máximo 512 KB.");
        }

        fotoPerfilRepository.save(new FotoPerfil(perfil.getId(), tipo, dados));
        perfil.setAvatarUrl("/api/perfis/" + perfil.getId() + "/foto?v=" + System.currentTimeMillis());
        return ResponseEntity.ok(perfilRepository.save(perfil));
    }

    @DeleteMapping("/me/foto")
    public ResponseEntity<Perfil> removerFoto() {
        Perfil perfil = usuarioAtual.exigir();
        fotoPerfilRepository.deleteById(perfil.getId());
        perfil.setAvatarUrl(null);
        return ResponseEntity.ok(perfilRepository.save(perfil));
    }

    @GetMapping("/{id}/foto")
    public ResponseEntity<byte[]> getFoto(@PathVariable Long id) {
        return fotoPerfilRepository.findById(id)
                .map(foto -> ResponseEntity.ok()
                        .contentType(MediaType.parseMediaType(foto.getTipo()))
                        // Cada troca muda o ?v= da URL, então pode ficar em cache
                        .cacheControl(CacheControl.maxAge(Duration.ofDays(30)).cachePublic())
                        .body(foto.getDados()))
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @GetMapping("/{id}/medalhas")
    public List<Medalha> getMedalhas(@PathVariable Long id) {
        return medalhaRepository.findByUsuarioId(id);
    }

    @Autowired
    private com.edufinance.backend.service.DesbloqueioService desbloqueioService;

    @GetMapping("/me/desbloqueios")
    public java.util.List<java.util.Map<String, Object>> meusDesbloqueios() {
        return desbloqueioService.listar(usuarioAtual.exigir());
    }

    @GetMapping("/me")
    public ResponseEntity<Perfil> getMyProfile() {
        Object principal = SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        String email;
        if (principal instanceof UserDetails) {
            email = ((UserDetails) principal).getUsername();
        } else {
            email = principal.toString();
        }
        
        Optional<Perfil> perfilOpt = perfilRepository.findByEmail(email).map(ofensivaService::registrarAcesso);
        return perfilOpt.map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @GetMapping("/{id}")
    public ResponseEntity<Perfil> getPerfil(@PathVariable Long id) {
        Optional<Perfil> perfilOpt = perfilRepository.findById(id);
        if (perfilOpt.isPresent()) {
            return ResponseEntity.ok(perfilOpt.get());
        } else {
            return ResponseEntity.notFound().build();
        }
    }

    @GetMapping("/ranking")
    public List<Perfil> getRanking() {
        return perfilRepository.findAllByOrderByXpDesc().stream().filter(p -> !p.isAdmin()).toList();
    }

    @PutMapping("/{id}")
    public ResponseEntity<Perfil> updateProfile(
            @PathVariable Long id,
            @RequestBody Map<String, String> request) {
        Optional<Perfil> perfilOpt = perfilRepository.findById(id);
        if (perfilOpt.isPresent()) {
            Perfil perfil = perfilOpt.get();
            if (request.containsKey("nome")) {
                perfil.setNome(request.get("nome"));
            }
            if (request.containsKey("name")) {
                perfil.setNome(request.get("name"));
            }
            if (request.containsKey("avatarUrl")) {
                perfil.setAvatarUrl(request.get("avatarUrl"));
            }
            if (request.containsKey("avatar_url")) {
                perfil.setAvatarUrl(request.get("avatar_url"));
            }
            Perfil atualizado = perfilRepository.save(perfil);
            return ResponseEntity.ok(atualizado);
        } else {
            return ResponseEntity.notFound().build();
        }
    }

    @PutMapping("/me/localizacao")
    public ResponseEntity<Perfil> updateLocalizacao(@RequestBody DadosLocalizacao dados) {
        Perfil perfil = usuarioAtual.exigir();

        String pais = limpar(dados.pais());
        String estado = limpar(dados.estado());
        String cidade = limpar(dados.cidade());

        if (pais != null) {
            pais = pais.toUpperCase(java.util.Locale.ROOT);
            if (!pais.matches("[A-Z]{2}")) {
                throw new RegraNegocioException(HttpStatus.BAD_REQUEST, "País inválido: use o código de duas letras (ex.: BR).");
            }
        }
        if (estado != null && pais == null) {
            throw new RegraNegocioException(HttpStatus.BAD_REQUEST, "Informe o país antes do estado.");
        }
        if (cidade != null && estado == null) {
            throw new RegraNegocioException(HttpStatus.BAD_REQUEST, "Informe o estado antes da cidade.");
        }
        if (estado != null && estado.length() > 60) {
            throw new RegraNegocioException(HttpStatus.BAD_REQUEST, "O estado deve ter no máximo 60 caracteres.");
        }
        if (cidade != null && cidade.length() > 80) {
            throw new RegraNegocioException(HttpStatus.BAD_REQUEST, "A cidade deve ter no máximo 80 caracteres.");
        }

        perfil.setPais(pais);
        perfil.setEstado(estado);
        perfil.setCidade(cidade);
        return ResponseEntity.ok(perfilRepository.save(perfil));
    }

    private static String limpar(String texto) {
        if (texto == null) {
            return null;
        }
        String limpo = texto.replaceAll("\\p{Cntrl}", " ").replaceAll("\\s+", " ").trim();
        return limpo.isEmpty() ? null : limpo;
    }

}

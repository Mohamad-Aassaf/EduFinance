package com.edufinance.backend.config;

import com.edufinance.backend.model.Perfil;
import com.edufinance.backend.repository.PerfilRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

// Garante a conta de administrador; o painel de administração só aparece para ela
@Component
public class ContaAdministrador implements ApplicationRunner {

    private final PerfilRepository perfilRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${edufinance.admin.email:admin@edufinance.com}")
    private String email;

    @Value("${finbot.admin.password:}")
    private String senha;

    public ContaAdministrador(PerfilRepository perfilRepository, PasswordEncoder passwordEncoder) {
        this.perfilRepository = perfilRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (senha == null || senha.isBlank()) {
            System.out.println("FINBOT_ADMIN_PASSWORD não definida: conta de administrador não criada.");
            return;
        }
        Perfil admin = perfilRepository.findByEmail(email).orElseGet(() -> {
            Perfil novo = new Perfil();
            novo.setEmail(email);
            novo.setNome("Administrador");
            novo.setSenha(passwordEncoder.encode(senha));
            System.out.println("Conta de administrador criada: " + email);
            return novo;
        });
        admin.setAdmin(true);
        admin.setBoasVindasConcluidas(true);
        perfilRepository.save(admin);
    }
}

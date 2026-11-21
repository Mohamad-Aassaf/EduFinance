package com.edufinance.backend.config;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.List;

// Criptomoedas são compradas em frações; o ddl-auto=update não troca o tipo de coluna existente
@Component
public class MigracaoQuantidade implements ApplicationRunner {

    private final JdbcTemplate jdbc;

    public MigracaoQuantidade(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void run(ApplicationArguments args) {
        List<String> tipo = jdbc.queryForList(
                "SELECT data_type FROM information_schema.columns WHERE table_name = 'portfolio_transactions' AND column_name = 'quantity'",
                String.class);
        if (!tipo.isEmpty() && !"double precision".equals(tipo.get(0))) {
            jdbc.execute("ALTER TABLE portfolio_transactions ALTER COLUMN quantity TYPE DOUBLE PRECISION");
            System.out.println("Migração: portfolio_transactions.quantity agora aceita frações.");
        }
    }
}

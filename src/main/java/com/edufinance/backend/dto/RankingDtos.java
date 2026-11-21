package com.edufinance.backend.dto;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

public final class RankingDtos {

    private RankingDtos() {
    }

    public record EntradaRanking(
            long posicao,
            Long id,
            String nome,
            int nivel,
            int xp,
            double saldoVirtual,
            String avatarUrl,
            String pais,
            String estado,
            String cidade) {
    }

    public record PaginaRanking(
            List<EntradaRanking> itens,
            int pagina,
            int tamanho,
            long total,
            int totalPaginas,
            long totalParticipantes,
            Long minhaPosicao) {
    }

    public record RespostaRanking(
            String escopo,
            String metrica,
            Map<String, String> local,
            List<String> camposFaltando,
            PaginaRanking ranking) {
    }

    public record PerfilPublico(
            Long id,
            String nome,
            int nivel,
            int xp,
            double saldoVirtual,
            String avatarUrl,
            String pais,
            String estado,
            String cidade,
            LocalDateTime criadoEm,
            List<String> medalhas,
            Long posicaoGlobal) {
    }

    public record DadosLocalizacao(String pais, String estado, String cidade) {
    }

    public record DadosGrupo(
            String nome,
            String descricao,
            String icone,
            String acesso,
            String metrica,
            String senha) {
    }

    public record DadosEntrada(String senha) {
    }

    public record DadosPapel(String papel) {
    }

    public record GrupoResumo(
            Long id,
            String nome,
            String descricao,
            String icone,
            String acesso,
            String metrica,
            long totalMembros,
            boolean souMembro,
            String meuPapel,
            Long minhaPosicao,
            String codigoConvite,
            LocalDateTime criadoEm) {
    }

    public record PaginaGrupos(
            List<GrupoResumo> itens,
            int pagina,
            int tamanho,
            long total,
            int totalPaginas) {
    }

    public record MembroGrupo(
            Long perfilId,
            String nome,
            String avatarUrl,
            String papel,
            LocalDateTime entrouEm) {
    }
}

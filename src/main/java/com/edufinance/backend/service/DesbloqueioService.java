package com.edufinance.backend.service;

import com.edufinance.backend.model.Licao;
import com.edufinance.backend.model.Perfil;
import com.edufinance.backend.model.PortfolioTransaction;
import com.edufinance.backend.model.ProgressoUsuario;
import com.edufinance.backend.repository.LicaoRepository;
import com.edufinance.backend.repository.PortfolioTransactionRepository;
import com.edufinance.backend.repository.ProgressoUsuarioRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

// Seções liberadas conforme o aluno avança na trilha: aprende o conceito antes de usar a ferramenta
@Service
public class DesbloqueioService {

    public record Recurso(String id, String nome, String descricao, String modulo, int ordem) {
    }

    public static final List<String> ORDEM_MODULOS = List.of("fundamentos", "planejamento", "investimentos", "economia", "cripto");

    private static final List<Recurso> RECURSOS = List.of(
            new Recurso("ranking", "Ranking", "Com o primeiro XP, você entra no ranking e pode criar grupos com os amigos.", "fundamentos", 1),
            new Recurso("simulador", "Simulador", "Agora que você entende juros compostos, veja quanto o seu dinheiro pode render.", "fundamentos", 2),
            new Recurso("historico", "Histórico", "Acompanhe suas simulações, operações e conversas com o FinBot.", "fundamentos", 2),
            new Recurso("mercado", "Mercado", "Você já sabe a diferença entre renda fixa e variável: hora de investir os R$ 100 mil virtuais.", "investimentos", 1),
            new Recurso("carteira", "Carteira", "Acompanhe seus investimentos, o lucro ou prejuízo e a saúde da carteira.", "investimentos", 1),
            new Recurso("cripto", "Criptomoedas no Mercado", "Você conheceu o que são criptomoedas e seus riscos: elas já podem ser negociadas.", "cripto", 1));

    private final LicaoRepository licaoRepository;
    private final ProgressoUsuarioRepository progressoRepository;
    private final PortfolioTransactionRepository transacaoRepository;

    public DesbloqueioService(LicaoRepository licaoRepository, ProgressoUsuarioRepository progressoRepository,
                              PortfolioTransactionRepository transacaoRepository) {
        this.licaoRepository = licaoRepository;
        this.progressoRepository = progressoRepository;
        this.transacaoRepository = transacaoRepository;
    }

    public List<Map<String, Object>> listar(Perfil perfil) {
        List<Licao> trilha = trilhaOrdenada();
        Set<Long> concluidas = progressoRepository.findByUsuarioId(perfil.getId()).stream()
                .filter(ProgressoUsuario::isConcluido).map(ProgressoUsuario::getLicaoId).collect(Collectors.toSet());
        Set<String> jaUsados = recursosJaUsados(perfil);
        if (perfil.isAdmin()) {
            RECURSOS.forEach(r -> jaUsados.add(r.id()));
        }

        List<Map<String, Object>> lista = new ArrayList<>();
        for (Recurso r : RECURSOS) {
            Optional<Licao> requisito = trilha.stream()
                    .filter(l -> r.modulo().equals(l.getModulo()) && l.getOrdemLicao() == r.ordem()).findFirst();
            boolean liberado = jaUsados.contains(r.id()) || requisito.map(l -> concluidas.contains(l.getId())).orElse(true);

            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", r.id());
            item.put("nome", r.nome());
            item.put("descricao", r.descricao());
            item.put("liberado", liberado);
            requisito.ifPresent(l -> {
                item.put("licaoId", l.getId());
                item.put("licaoTitulo", l.getTitulo());
                int posicao = trilha.indexOf(l);
                long faltam = trilha.subList(0, posicao + 1).stream().filter(x -> !concluidas.contains(x.getId())).count();
                item.put("aulasFaltando", liberado ? 0 : faltam);
            });
            lista.add(item);
        }
        return lista;
    }

    public Set<String> liberados(Perfil perfil) {
        return listar(perfil).stream().filter(i -> Boolean.TRUE.equals(i.get("liberado")))
                .map(i -> (String) i.get("id")).collect(Collectors.toCollection(LinkedHashSet::new));
    }

    public void exigir(Perfil perfil, String recurso) {
        listar(perfil).stream()
                .filter(i -> recurso.equals(i.get("id")) && !Boolean.TRUE.equals(i.get("liberado")))
                .findFirst()
                .ifPresent(i -> {
                    throw new RegraNegocioException(HttpStatus.FORBIDDEN, "Seção bloqueada (" + i.get("nome")
                            + "): conclua a aula \"" + i.get("licaoTitulo") + "\" na trilha para liberar.");
                });
    }

    public List<String> nomes(Collection<String> ids) {
        return RECURSOS.stream().filter(r -> ids.contains(r.id())).map(Recurso::nome).toList();
    }

    private List<Licao> trilhaOrdenada() {
        return licaoRepository.findAll().stream()
                .sorted(Comparator.<Licao>comparingInt(l -> {
                            int i = ORDEM_MODULOS.indexOf(l.getModulo());
                            return i < 0 ? ORDEM_MODULOS.size() : i;
                        })
                        .thenComparingInt(Licao::getOrdemLicao))
                .toList();
    }

    // A trava vale para todos; a única exceção é a Carteira de quem tem ativos, para ninguém ficar sem poder vender
    private Set<String> recursosJaUsados(Perfil perfil) {
        Set<String> usados = new HashSet<>();
        Map<String, Double> posicoes = new HashMap<>();
        for (PortfolioTransaction tx : transacaoRepository.findByUsuarioIdOrderByCreatedAtDesc(perfil.getId())) {
            double sinal = "buy".equals(tx.getTransactionType()) ? 1 : -1;
            posicoes.merge(tx.getStockCode(), sinal * tx.getQuantity(), Double::sum);
        }
        if (posicoes.values().stream().anyMatch(q -> q > 1e-9)) {
            usados.add("carteira");
        }
        return usados;
    }
}

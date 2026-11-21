package com.edufinance.backend.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class CotacaoService {

    public record Ativo(String codigo, String nome, String classe, String fonteId, double precoReferencia) {
    }

    public record Cotacao(String symbol, String shortName, String longName, String classe,
                          double regularMarketPrice, double regularMarketChangePercent,
                          List<Double> historico, boolean cotacaoReal, Instant atualizadoEm) {
    }

    private static final List<Ativo> CATALOGO = List.of(
            new Ativo("PETR4", "Petrobras PN", "acao", "PETR4", 42.0),
            new Ativo("VALE3", "Vale ON", "acao", "VALE3", 60.0),
            new Ativo("ITUB4", "Itaú Unibanco PN", "acao", "ITUB4", 38.0),
            new Ativo("MGLU3", "Magazine Luiza ON", "acao", "MGLU3", 9.0),
            new Ativo("BBAS3", "Banco do Brasil ON", "acao", "BBAS3", 22.0),
            new Ativo("WEGE3", "WEG ON", "acao", "WEGE3", 45.0),
            new Ativo("ABEV3", "Ambev ON", "acao", "ABEV3", 13.0),
            new Ativo("TAEE11", "Taesa Unit", "acao", "TAEE11", 36.0),
            new Ativo("MXRF11", "Maxi Renda FII", "fii", "MXRF11", 9.5),
            new Ativo("HGLG11", "CSHG Logística FII", "fii", "HGLG11", 155.0),
            new Ativo("KNRI11", "Kinea Renda Imobiliária FII", "fii", "KNRI11", 145.0),
            new Ativo("BTC", "Bitcoin", "cripto", "bitcoin", 350000.0),
            new Ativo("ETH", "Ethereum", "cripto", "ethereum", 9500.0),
            new Ativo("SOL", "Solana", "cripto", "solana", 400.0));

    // Ativos de treino antigos: saem do Mercado, mas quem já tem pode vender
    private static final Map<String, Ativo> LEGADO = Map.of(
            "DEMO3", new Ativo("DEMO3", "Demonstração S/A", "acao", null, 25.50),
            "FAKE4", new Ativo("FAKE4", "Falsa Holding Ltda", "acao", null, 10.00),
            "TEST11", new Ativo("TEST11", "Fundo de Teste Simulado", "fii", null, 100.00));

    // Sem token, a brapi só libera estes papéis de teste
    private static final Set<String> BRAPI_SEM_TOKEN = Set.of("PETR4", "VALE3", "ITUB4", "MGLU3");
    private static final Duration VALIDADE = Duration.ofMinutes(20);

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();
    private final ObjectMapper json = new ObjectMapper();
    private final Map<String, Cotacao> ultimas = new ConcurrentHashMap<>();
    private volatile Instant atualizadoEm = Instant.EPOCH;

    @Value("${brapi.token:}")
    private String brapiToken;

    public synchronized List<Cotacao> listar() {
        if (Duration.between(atualizadoEm, Instant.now()).compareTo(VALIDADE) > 0) {
            atualizar();
        }
        List<Cotacao> lista = new ArrayList<>();
        for (Ativo a : CATALOGO) {
            lista.add(ultimas.getOrDefault(a.codigo(), referencia(a)));
        }
        return lista;
    }

    public Ativo exigirAtivo(String codigo) {
        for (Ativo a : CATALOGO) {
            if (a.codigo().equals(codigo)) return a;
        }
        Ativo legado = LEGADO.get(codigo);
        if (legado != null) return legado;
        throw new RegraNegocioException(HttpStatus.BAD_REQUEST, "Ativo não negociado no EduFinance: " + codigo);
    }

    public boolean ehLegado(String codigo) {
        return LEGADO.containsKey(codigo);
    }

    public double precoAtual(String codigo) {
        Ativo ativo = exigirAtivo(codigo);
        if (LEGADO.containsKey(codigo)) return ativo.precoReferencia();
        return listar().stream().filter(c -> c.symbol().equals(codigo)).findFirst()
                .map(Cotacao::regularMarketPrice).orElse(ativo.precoReferencia());
    }

    public Map<String, Double> precosLegado() {
        Map<String, Double> precos = new LinkedHashMap<>();
        LEGADO.values().forEach(a -> precos.put(a.codigo(), a.precoReferencia()));
        return precos;
    }

    private void atualizar() {
        Instant inicio = Instant.now();
        boolean temToken = brapiToken != null && !brapiToken.isBlank();
        List<Ativo> esperados = new ArrayList<>();
        for (Ativo a : CATALOGO) {
            if (a.classe().equals("cripto")) {
                esperados.add(a);
            } else if (temToken || BRAPI_SEM_TOKEN.contains(a.fonteId())) {
                esperados.add(a);
                // Uma de cada vez: em paralelo a brapi responde 429
                buscarBrapi(a).join();
            }
        }
        buscarCripto().join();
        boolean completo = esperados.stream().allMatch(a -> {
            Cotacao c = ultimas.get(a.codigo());
            return c != null && !c.atualizadoEm().isBefore(inicio);
        });
        // Se alguma cotação falhou, tenta de novo em 1 minuto em vez de esperar o cache inteiro
        atualizadoEm = completo ? Instant.now() : Instant.now().minus(VALIDADE).plusSeconds(60);
    }

    private CompletableFuture<Void> buscarBrapi(Ativo a) {
        String url = "https://brapi.dev/api/quote/" + a.fonteId() + "?range=1mo&interval=1d"
                + (brapiToken == null || brapiToken.isBlank() ? "" : "&token=" + brapiToken);
        return get(url).thenAccept(corpo -> {
            JsonNode r = corpo.path("results").path(0);
            double preco = r.path("regularMarketPrice").asDouble(0);
            if (preco <= 0) return;
            List<Double> historico = new ArrayList<>();
            for (JsonNode p : r.path("historicalDataPrice")) {
                double fechamento = p.path("close").asDouble(0);
                if (fechamento > 0) historico.add(fechamento);
            }
            historico.add(preco);
            ultimas.put(a.codigo(), new Cotacao(a.codigo(), a.nome(), r.path("longName").asText(a.nome()), a.classe(),
                    preco, r.path("regularMarketChangePercent").asDouble(0), historico, true, Instant.now()));
        }).exceptionally(e -> {
            System.err.println("Cotação de " + a.codigo() + " indisponível: " + e.getMessage());
            return null;
        });
    }

    private CompletableFuture<Void> buscarCripto() {
        StringJoiner ids = new StringJoiner(",");
        CATALOGO.stream().filter(a -> a.classe().equals("cripto")).forEach(a -> ids.add(a.fonteId()));
        String url = "https://api.coingecko.com/api/v3/coins/markets?vs_currency=brl&sparkline=true&ids=" + ids;
        return get(url).thenAccept(corpo -> {
            for (JsonNode c : corpo) {
                Ativo a = CATALOGO.stream().filter(x -> x.fonteId().equals(c.path("id").asText())).findFirst().orElse(null);
                double preco = c.path("current_price").asDouble(0);
                if (a == null || preco <= 0) continue;
                // O sparkline da CoinGecko vem em dólar: reescala pela cotação atual em reais
                JsonNode pontos = c.path("sparkline_in_7d").path("price");
                List<Double> historico = new ArrayList<>();
                double ultimo = pontos.size() > 0 ? pontos.get(pontos.size() - 1).asDouble(0) : 0;
                for (int i = 0; i < pontos.size() && ultimo > 0; i += 6) {
                    historico.add(Math.round(pontos.get(i).asDouble() * preco / ultimo * 100) / 100.0);
                }
                historico.add(preco);
                ultimas.put(a.codigo(), new Cotacao(a.codigo(), a.nome(), a.nome(), a.classe(), preco,
                        c.path("price_change_percentage_24h").asDouble(0), historico, true, Instant.now()));
            }
        }).exceptionally(e -> {
            System.err.println("Cotações de cripto indisponíveis: " + e.getMessage());
            return null;
        });
    }

    private CompletableFuture<JsonNode> get(String url) {
        HttpRequest req = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(10))
                .header("Accept", "application/json").GET().build();
        return http.sendAsync(req, HttpResponse.BodyHandlers.ofString()).thenApply(resp -> {
            if (resp.statusCode() != 200) throw new IllegalStateException("HTTP " + resp.statusCode());
            try {
                return json.readTree(resp.body());
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        });
    }

    private static Cotacao referencia(Ativo a) {
        return new Cotacao(a.codigo(), a.nome(), a.nome(), a.classe(), a.precoReferencia(), 0, List.of(), false, null);
    }
}

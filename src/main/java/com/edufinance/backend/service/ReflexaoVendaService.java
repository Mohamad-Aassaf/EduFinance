package com.edufinance.backend.service;

import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

@Service
public class ReflexaoVendaService {

    private record Motivo(String rotulo, String conceito, String textoPadrao) {
    }

    private static final Map<String, Motivo> MOTIVOS = new LinkedHashMap<>();

    static {
        MOTIVOS.put("precisa_dinheiro", new Motivo("Preciso do dinheiro", "Reserva de emergência",
                "Precisar do dinheiro é um motivo legítimo. Mas dinheiro com data marcada para ser usado costuma ficar "
                        + "na **reserva de emergência**, em renda fixa com liquidez diária, porque ações podem estar em queda "
                        + "justamente quando você precisar delas."
                        + "\n\n**Para refletir:** esse gasto poderia ter saído de uma reserva de emergência?"));
        MOTIVOS.put("caiu_medo", new Motivo("Caiu e estou com medo", "Aversão à perda",
                "Sentir medo quando o preço cai é natural: a **aversão à perda** faz uma perda doer cerca de duas vezes "
                        + "mais do que um ganho do mesmo tamanho alegra. Enquanto você não vende, a perda está só no papel; "
                        + "vender na queda transforma essa perda em real."
                        + "\n\n**Para refletir:** o motivo pelo qual você comprou mudou, ou só o preço mudou?"));
        MOTIVOS.put("subiu_lucro", new Motivo("Subiu e quero garantir o lucro", "Efeito disposição",
                "Realizar lucro pode fazer sentido se você atingiu o seu objetivo. Só fique atento ao **efeito disposição**: "
                        + "a tendência de vender rápido o que está subindo e segurar por muito tempo o que está caindo."
                        + "\n\n**Para refletir:** quando comprou, você tinha definido um preço-alvo ou um prazo?"));
        MOTIVOS.put("oportunidade", new Motivo("Achei um investimento melhor", "Custo de oportunidade",
                "Trocar de investimento envolve **custo de oportunidade**: você abre mão do que este ativo pode render "
                        + "para buscar outro. Compare não só o retorno esperado, mas também o risco, o prazo e a liquidez."
                        + "\n\n**Para refletir:** o novo investimento combina com o seu objetivo e com o risco que você aceita correr?"));
        MOTIVOS.put("rebalancear", new Motivo("Rebalancear a carteira", "Rebalanceamento",
                "**Rebalancear** é vender parte do que cresceu demais para voltar à divisão que você planejou. "
                        + "Isso mantém o risco da carteira sob controle e evita depender de um único ativo."
                        + "\n\n**Para refletir:** qual percentual da carteira você quer manter em cada ativo?"));
        MOTIVOS.put("noticia", new Motivo("Vi uma notícia ou dica", "Efeito manada",
                "Decidir pelo que todo mundo está fazendo é o **efeito manada**. Muitas vezes, quando a notícia chega até "
                        + "você, o preço já reagiu a ela."
                        + "\n\n**Para refletir:** essa notícia muda o valor da empresa no longo prazo ou só o humor do mercado hoje?"));
        MOTIVOS.put("outro", new Motivo("Outro motivo", "Decisão consciente",
                "Antes de vender, vale revisar o **porquê** de ter comprado. Uma boa decisão de venda costuma estar ligada "
                        + "a um objetivo, e não à emoção do momento."
                        + "\n\n**Para refletir:** se você não tivesse este ativo hoje, compraria pelo preço atual?"));
    }

    private final FinBotService finBotService;

    public ReflexaoVendaService(FinBotService finBotService) {
        this.finBotService = finBotService;
    }

    public Map<String, Object> refletir(Map<String, Object> dados) {
        String codigoMotivo = texto(dados.get("motivo"), 40);
        Motivo motivo = MOTIVOS.getOrDefault(codigoMotivo, MOTIVOS.get("outro"));
        String ativo = texto(dados.get("ativo"), 12).toUpperCase(Locale.ROOT);
        String comentario = texto(dados.get("comentario"), 300);
        int quantidade = (int) numero(dados.get("quantidade"));
        int emCarteira = (int) numero(dados.get("quantidadeEmCarteira"));
        double precoMedio = numero(dados.get("precoMedio"));
        double precoAtual = numero(dados.get("precoAtual"));
        double peso = numero(dados.get("pesoCarteira"));

        if (ativo.isEmpty() || quantidade <= 0 || precoMedio <= 0 || precoAtual <= 0) {
            throw new RegraNegocioException(org.springframework.http.HttpStatus.BAD_REQUEST, "Dados da venda incompletos.");
        }

        double resultadoPct = (precoAtual / precoMedio - 1) * 100;
        double valorVenda = quantidade * precoAtual;
        double resultadoReais = quantidade * (precoAtual - precoMedio);

        String resumo = String.format(Locale.forLanguageTag("pt-BR"),
                "Você vai vender %d de %d %s (%s da carteira em ações). Preço médio R$ %.2f, preço atual R$ %.2f: "
                        + "%s de %.1f%%, ou R$ %.2f nesta venda.",
                quantidade, emCarteira, ativo, porcentagem(peso), precoMedio, precoAtual,
                resultadoPct >= 0 ? "lucro" : "prejuízo", Math.abs(resultadoPct), Math.abs(resultadoReais));

        String situacao = "Situação do aluno: " + resumo
                + "\nMotivo escolhido: " + motivo.rotulo() + "."
                + (comentario.isEmpty() ? "" : "\nEle explicou com as próprias palavras: \"" + comentario + "\"")
                + "\nConceito a explorar: " + motivo.conceito() + ".";

        String resposta = finBotService.refletir(situacao);
        boolean iaRespondeu = resposta != null && !resposta.isBlank()
                && !resposta.startsWith("❌") && !resposta.startsWith("Erro na API") && !resposta.startsWith("O modelo não");

        Map<String, Object> saida = new LinkedHashMap<>();
        saida.put("resumo", resumo);
        saida.put("conceito", motivo.conceito());
        saida.put("resposta", iaRespondeu ? resposta : motivo.textoPadrao());
        saida.put("fonte", iaRespondeu ? "ia" : "padrao");
        if (resultadoReais > 0 && valorVenda > 20000) {
            saida.put("dicaImposto", "Na vida real, quem vende mais de R$ 20 mil em ações no mês paga 15% de IR sobre o lucro. "
                    + "Abaixo desse valor, o lucro com ações à vista é isento.");
        }
        return saida;
    }

    private static String porcentagem(double peso) {
        return String.format(Locale.forLanguageTag("pt-BR"), "%.0f%%", Math.max(0, Math.min(100, peso)));
    }

    private static String texto(Object valor, int limite) {
        if (valor == null) return "";
        String s = valor.toString().replaceAll("[\\r\\n\"]+", " ").trim();
        return s.length() > limite ? s.substring(0, limite) : s;
    }

    private static double numero(Object valor) {
        try {
            double d = Double.parseDouble(String.valueOf(valor));
            return Double.isFinite(d) ? d : 0;
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}

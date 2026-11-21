package com.edufinance.backend.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

// Corrige respostas abertas comparando com uma resposta de referência: a IA só marca quais ideias
// aparecem, e a nota sai dessa contagem, não da opinião do modelo
@Service
public class BoasVindasService {

    public record Ideia(String chave, String pergunta, String rotulo) {
    }

    public record PerguntaAberta(String pergunta, String tema, String respostaReferencia, List<Ideia> ideias) {
    }

    public static final PerguntaAberta INTRO = new PerguntaAberta(
            "O que é educação financeira?",
            "dinheiro, finanças pessoais ou economia",
            "Educação financeira é o conjunto de conhecimentos e hábitos que "
                    + "ajudam a pessoa a cuidar bem do próprio dinheiro: saber quanto ganha e quanto gasta, montar um orçamento, "
                    + "poupar, evitar dívidas caras, ter uma reserva de emergência, planejar objetivos e investir com consciência, "
                    + "para tomar decisões melhores e ter mais segurança hoje e no futuro.",
            List.of(
                    new Ideia("orcamento", "organizar o orçamento, controlar os gastos, gastar menos do que ganha ou saber quanto ganha e quanto gasta",
                            "organizar o orçamento e controlar os gastos"),
                    new Ideia("poupar", "poupar, guardar dinheiro, não gastar tudo ou ter uma reserva de emergência",
                            "poupar e ter uma reserva de emergência"),
                    new Ideia("dividas", "evitar dívidas ou usar o crédito com cuidado", "evitar dívidas"),
                    new Ideia("planejar", "planejar objetivos ou pensar no futuro financeiro", "planejar objetivos para o futuro"),
                    new Ideia("investir", "investir o dinheiro", "investir com consciência")));

    private static final Pattern ELOGIO = Pattern.compile(
            "caminho certo|parab[ée]ns|muito bem|[óo]tim[oa]|excelente|acertou|mandou bem|boa resposta|correto",
            Pattern.CASE_INSENSITIVE);

    private static final Pattern FORA_DO_ASSUNTO = Pattern.compile(
            "n[ãa]o (tem|est[áa]) (a ver|rela)|n[ãa]o fala|fora do assunto|outro assunto|n[ãa]o responde",
            Pattern.CASE_INSENSITIVE);

    private final WebClient webClient;
    private final FinBotService finBotService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Value("${finbot.boasvindas.model:mistral:7b}")
    private String modelo;

    public BoasVindasService(WebClient.Builder webClientBuilder, FinBotService finBotService) {
        this.webClient = webClientBuilder.build();
        this.finBotService = finBotService;
    }

    public Map<String, Object> avaliar(String resposta) {
        return avaliar(INTRO, resposta);
    }

    public Map<String, Object> avaliar(PerguntaAberta p, String resposta) {
        Map<String, Object> resultado = new LinkedHashMap<>();
        resultado.put("pergunta", p.pergunta());
        resultado.put("respostaReferencia", p.respostaReferencia());

        JsonNode marcacoes;
        try {
            marcacoes = classificar(p, resposta);
        } catch (Exception e) {
            System.err.println("Avaliação com " + modelo + " falhou: " + e.getMessage());
            resultado.put("nota", null);
            resultado.put("acertos", "");
            resultado.put("faltou", "");
            resultado.put("ideias", List.of());
            resultado.put("feedback", "Não consegui falar com a IA agora, então não dei nota para a sua resposta. "
                    + "Compare o que você escreveu com a resposta de referência abaixo.");
            resultado.put("avaliadoPorIa", false);
            return resultado;
        }

        boolean relacionada = marcacoes.path("relacionada").asBoolean(false);
        List<String> presentes = new ArrayList<>();
        List<String> ausentes = new ArrayList<>();
        List<Map<String, Object>> ideias = new ArrayList<>();
        for (Ideia ideia : p.ideias()) {
            boolean presente = relacionada && marcacoes.path(ideia.chave()).asBoolean(false);
            (presente ? presentes : ausentes).add(ideia.rotulo());
            ideias.add(Map.of("ideia", ideia.rotulo(), "presente", presente));
        }

        int nota = relacionada ? (int) Math.round(3 + 7.0 * presentes.size() / p.ideias().size()) : 0;

        resultado.put("nota", nota);
        resultado.put("acertos", relacionada
                ? (presentes.isEmpty() ? "Sua resposta está no assunto certo, mas ainda não trouxe as ideias principais." : "Você falou em " + juntar(presentes) + ".")
                : "");
        resultado.put("faltou", !relacionada
                ? "A resposta não fala do assunto da pergunta."
                : ausentes.isEmpty() ? "" : "Também faz parte: " + juntar(ausentes) + ".");
        resultado.put("ideias", ideias);
        resultado.put("feedback", escreverFeedback(p, resposta, nota, relacionada, presentes, ausentes));
        resultado.put("avaliadoPorIa", true);
        return resultado;
    }

    private JsonNode classificar(PerguntaAberta p, String resposta) throws Exception {
        StringBuilder pedido = new StringBuilder("Pergunta feita ao aluno: \"" + p.pergunta() + "\"\n\n")
                .append("Resposta de referência (correta): \"").append(p.respostaReferencia()).append("\"\n\n")
                .append("Resposta do aluno: \"").append(resposta.replace("\"", "'")).append("\"\n\n")
                .append("Marque true ou false:\n")
                .append("- relacionada: a resposta do aluno tenta responder à pergunta, falando de ").append(p.tema())
                .append("? (false se fala de outro assunto ou se não faz sentido)\n");
        Map<String, Object> propriedades = new LinkedHashMap<>();
        propriedades.put("relacionada", Map.of("type", "boolean"));
        for (Ideia ideia : p.ideias()) {
            pedido.append("- ").append(ideia.chave()).append(": a resposta do aluno diz, mesmo com outras palavras, que ")
                    .append(ideia.pergunta()).append("?\n");
            propriedades.put(ideia.chave(), Map.of("type", "boolean"));
        }
        Map<String, Object> formato = Map.of(
                "type", "object",
                "properties", propriedades,
                "required", new ArrayList<>(propriedades.keySet()));

        String conteudo = chamarOllama(
                "Você é um avaliador rigoroso. Analise APENAS o que está escrito na resposta do aluno, sem supor nada. "
                        + "Só marque true se a ideia estiver de fato na resposta do aluno. Responda só com JSON.",
                pedido.toString(), formato, 0);
        JsonNode marcacoes = objectMapper.readTree(conteudo);
        if (!marcacoes.path("relacionada").isBoolean()) {
            throw new IllegalStateException("resposta fora do formato: " + conteudo);
        }
        return marcacoes;
    }

    private String escreverFeedback(PerguntaAberta p, String resposta, int nota, boolean relacionada,
                                    List<String> presentes, List<String> ausentes) {
        String tom;
        if (!relacionada) {
            tom = "A resposta NÃO responde à pergunta. Diga isso com gentileza, sem elogiar a resposta e sem dizer que o "
                    + "aluno está no caminho certo. Explique em uma frase a ideia central da resposta de referência.";
        } else if (nota <= 5) {
            tom = "A resposta está incompleta. Reconheça o que o aluno citou, sem exagerar nos elogios, e explique o que faltou.";
        } else if (nota <= 8) {
            tom = "A resposta é boa, mas não completa. Elogie o que o aluno acertou e mencione o que faltou.";
        } else {
            tom = "A resposta está completa. Parabenize o aluno com entusiasmo.";
        }

        String pedido = "Pergunta: " + p.pergunta() + "\nResposta de referência: " + p.respostaReferencia()
                + "\nResposta do aluno: \"" + resposta.replace("\"", "'") + "\"\n"
                + "Nota: " + nota + " de 10.\n"
                + "Ideias que o aluno citou: " + (presentes.isEmpty() ? "nenhuma" : String.join("; ", presentes)) + ".\n"
                + "Ideias que faltaram: " + (ausentes.isEmpty() ? "nenhuma" : String.join("; ", ausentes)) + ".\n\n"
                + tom + "\nUse só informações da resposta de referência. Escreva no máximo 3 frases curtas, falando "
                + "direto com o aluno. Não mencione a nota. Responda em JSON: {\"feedback\": \"...\"}.";

        try {
            String conteudo = chamarOllama(
                    "Você é o Professor FinBot, tutor de educação financeira da plataforma EduFinance. Fale em português "
                            + "do Brasil, de forma acolhedora e sincera, tratando o aluno por 'você'.",
                    pedido, Map.of("type", "object", "properties", Map.of("feedback", Map.of("type", "string")),
                            "required", List.of("feedback")),
                    0.3);
            String feedback = objectMapper.readTree(conteudo).path("feedback").asText("").trim();
            // Nota baixa nunca recebe elogio
            if (!feedback.isEmpty() && !(nota <= 3 && ELOGIO.matcher(feedback).find())) {
                if (!relacionada && !FORA_DO_ASSUNTO.matcher(feedback).find()) {
                    feedback = "Hmm, essa resposta não responde à pergunta. " + feedback;
                }
                return feedback;
            }
        } catch (Exception e) {
            System.err.println("Feedback com " + modelo + " falhou: " + e.getMessage());
        }
        return feedbackPadrao(relacionada, nota, ausentes);
    }

    private static String feedbackPadrao(boolean relacionada, int nota, List<String> ausentes) {
        if (!relacionada) {
            return "Hmm, essa resposta não responde à pergunta. Leia a resposta de referência abaixo e tente de novo com as suas palavras!";
        }
        if (ausentes.isEmpty()) {
            return "Resposta completa! Você entendeu as ideias principais.";
        }
        return (nota <= 5 ? "Você começou bem, mas ainda dá para ir além. " : "Boa resposta! ")
                + "Também faz parte: " + juntar(ausentes) + ".";
    }

    private String chamarOllama(String instrucoes, String pedido, Map<String, Object> formato, double temperatura)
            throws Exception {
        Map<String, Object> corpo = Map.of(
                "model", modelo,
                "messages", List.of(
                        Map.of("role", "system", "content", instrucoes),
                        Map.of("role", "user", "content", pedido)),
                "stream", false,
                "format", formato,
                "options", Map.of("temperature", temperatura));

        String respostaOllama = webClient.post()
                .uri(finBotService.getOllamaApiUrl() + "/api/chat")
                .header("Content-Type", "application/json")
                .bodyValue(corpo)
                .retrieve()
                .bodyToMono(String.class)
                .timeout(Duration.ofMinutes(3))
                .block();
        return objectMapper.readTree(respostaOllama).path("message").path("content").asText();
    }

    private static String juntar(List<String> itens) {
        if (itens.size() <= 1) {
            return String.join("", itens);
        }
        return String.join(", ", itens.subList(0, itens.size() - 1)) + " e " + itens.get(itens.size() - 1);
    }
}

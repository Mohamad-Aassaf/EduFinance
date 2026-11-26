package com.edufinance.backend.service;

import com.edufinance.backend.model.ChatMessage;
import com.edufinance.backend.model.ChatSession;
import com.edufinance.backend.repository.ChatMessageRepository;
import com.edufinance.backend.model.ConfiguracaoSistema;
import com.edufinance.backend.model.Perfil;
import com.edufinance.backend.repository.ChatSessionRepository;
import com.edufinance.backend.repository.ConfiguracaoSistemaRepository;
import jakarta.annotation.PostConstruct;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.kwabenaberko.newsapilib.models.Article;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import reactor.core.Disposable;
import reactor.core.Disposables;
import reactor.core.scheduler.Schedulers;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Service
public class FinBotService {

    @Value("${ollama.api.url:http://localhost:11434}")
    private String ollamaApiUrl;

    @Value("${ollama.default.model:llama3.2:1b}")
    private String defaultModel;

    // Modelos de 1B erram conceitos ao explicar; a reflexão de venda usa um modelo maior
    @Value("${finbot.reflexao.model:mistral:7b}")
    private String modeloReflexao;

    private String activeHostMode = "pc";
    private String pcUrl = "http://localhost:11434";
    @Value("${ollama.notebook.url:http://localhost:11434}")
    private String notebookUrl;
    private String customUrl = "http://localhost:11434";

    public String getOllamaApiUrl() {
        if ("pc".equalsIgnoreCase(activeHostMode)) {
            return pcUrl;
        } else if ("custom".equalsIgnoreCase(activeHostMode)) {
            return customUrl;
        } else {
            return (notebookUrl != null && !notebookUrl.isBlank()) ? notebookUrl : ollamaApiUrl;
        }
    }

    private static final Set<String> HOST_MODES = Set.of("pc", "notebook", "custom");

    @PostConstruct
    void carregarConfig() {
        // OLLAMA_API_URL define o PC; o banco pode sobrescrever
        pcUrl = ollamaApiUrl;
        try {
            Map<String, String> salvas = new HashMap<>();
            configRepository.findAll().forEach(c -> salvas.put(c.getChave(), c.getValor()));
            String modo = salvas.get("finbot.hostMode");
            if (modo != null && HOST_MODES.contains(modo)) {
                activeHostMode = modo;
            }
            pcUrl = salvas.getOrDefault("finbot.pcUrl", pcUrl);
            notebookUrl = salvas.getOrDefault("finbot.notebookUrl", notebookUrl);
            customUrl = salvas.getOrDefault("finbot.customUrl", customUrl);
        } catch (Exception e) {
            System.err.println("Configuração da IA: usando os valores padrão (" + e.getMessage() + ")");
        }
    }

    public Map<String, Object> getPublicConfig() {
        return Map.of("activeHostMode", activeHostMode);
    }

    public Map<String, Object> getConfig() {
        Map<String, Object> config = new LinkedHashMap<>();
        config.put("activeHostMode", activeHostMode);
        config.put("currentUrl", getOllamaApiUrl());
        config.put("pcUrl", pcUrl);
        config.put("notebookUrl", notebookUrl);
        config.put("customUrl", customUrl);
        return config;
    }

    public Map<String, Object> updateConfig(Map<String, String> request) {
        String modo = request.get("activeHostMode");
        if (modo != null) {
            if (!HOST_MODES.contains(modo)) {
                throw new RegraNegocioException(HttpStatus.BAD_REQUEST, "Servidor de IA inválido.");
            }
            this.activeHostMode = modo;
        }
        this.pcUrl = urlOuAtual(request.get("pcUrl"), pcUrl);
        this.notebookUrl = urlOuAtual(request.get("notebookUrl"), notebookUrl);
        this.customUrl = urlOuAtual(request.get("customUrl"), customUrl);

        configRepository.save(new ConfiguracaoSistema("finbot.hostMode", activeHostMode));
        configRepository.save(new ConfiguracaoSistema("finbot.pcUrl", pcUrl));
        configRepository.save(new ConfiguracaoSistema("finbot.notebookUrl", notebookUrl));
        configRepository.save(new ConfiguracaoSistema("finbot.customUrl", customUrl));
        return getConfig();
    }

    private static String urlOuAtual(String nova, String atual) {
        if (nova == null || nova.isBlank()) {
            return atual;
        }
        String url = nova.trim().replaceAll("/+$", "");
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            throw new RegraNegocioException(HttpStatus.BAD_REQUEST,
                    "O endereço do servidor deve começar com http:// ou https://.");
        }
        return url;
    }

    public Map<String, Object> checkStatus() {
        return testarServidor(getOllamaApiUrl(), activeHostMode);
    }

    public Map<String, Object> testarServidor(String targetUrl, String rotulo) {
        targetUrl = urlOuAtual(targetUrl, getOllamaApiUrl());
        boolean online = false;
        String message = "";
        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> response = webClient.get()
                    .uri(targetUrl + "/api/tags")
                    .retrieve()
                    .bodyToMono(Map.class)
                    .timeout(Duration.ofSeconds(3))
                    .block();
            online = response != null;
            message = online ? "Ollama conectado com sucesso!" : "Ollama não respondeu.";
        } catch (Exception e) {
            message = "Servidor " + rotulo.toUpperCase() + " em " + targetUrl + " indisponível.";
        }
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("online", online);
        res.put("url", targetUrl);
        res.put("hostMode", rotulo);
        res.put("message", message);
        return res;
    }

    private final WebClient webClient;
    private final ChatSessionRepository sessionRepository;
    private final ChatMessageRepository messageRepository;
    private final ConfiguracaoSistemaRepository configRepository;
    private final KnowledgeBaseService knowledgeBaseService;
    private final WebSearchService webSearchService;
    private final NewsService newsService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public static final String MODE_CLOSED = "closed";
    public static final String MODE_OPEN = "open";

    // Últimas mensagens enviadas ao modelo; o resto da conversa estoura a janela de contexto
    private static final int MAX_HISTORICO = 8;
    // Perguntas curtas costumam ser continuações ("e no Tesouro?") e precisam da anterior na busca
    private static final int PALAVRAS_PERGUNTA_CURTA = 6;

    @Value("${finbot.num-ctx:8192}")
    private int numCtx;

    @Value("${finbot.temperature:0.3}")
    private double temperatura;

    private record Contexto(String texto, List<Map<String, String>> fontes) {
    }

    /** Tudo que é preciso para gerar uma resposta e depois salvá-la. */
    public record Preparo(ChatSession sessao, Long userId, String modelo, String pergunta, String modo,
            List<Map<String, String>> mensagens, List<Map<String, String>> fontes, String aviso,
            String respostaFixa, boolean regenerar, ChatMessage respostaAntiga, boolean temporario) {
    }

    // Ordem de preferência: o 1B erra conceitos, então só é escolhido se for o único instalado
    public static final List<Map<String, Object>> AVAILABLE_MODELS = List.of(
            Map.of("id", "mistral:7b", "name", "Mistral 7B", "size", "4.4 GB", "description",
                    "Melhor qualidade em PT-BR", "badge", "🌟 Recomendado"),
            Map.of("id", "gemma4:12b", "name", "Gemma 4 12B", "size", "7.6 GB", "description",
                    "Modelo Google, máxima qualidade", "badge", "🔬 Avançado"),
            Map.of("id", "llama3.2:1b", "name", "Llama 3.2 1B", "size", "1.3 GB", "description",
                    "Mais rápido, mas erra mais conceitos", "badge", "⚡ Rápido"));

    private static final String SYSTEM_PROMPT = """
            Você é o Professor FinBot, tutor de educação financeira do EduFinance, uma plataforma de ensino \
            para jovens e iniciantes.

            IDIOMA E TOM
            - Responda SEMPRE em português do Brasil, com linguagem simples, amigável e direta, falando com o aluno ("você").
            - Não cumprimente nem se apresente; vá direto ao assunto.

            ASSUNTO
            - Fale apenas de educação financeira: orçamento, dívidas, reserva de emergência, juros, inflação, Selic, \
            renda fixa, renda variável, ações, FIIs, Tesouro Direto, CDB, LCI, LCA, criptomoedas, diversificação e planejamento.
            - Se a pergunta fugir desses temas, diga com gentileza que só pode ajudar com finanças e sugira uma pergunta relacionada.

            SEM RECOMENDAÇÕES
            - Nunca diga para comprar, vender ou manter um ativo específico, nem aponte quais ações, fundos ou \
            criptomoedas são "bons".
            - Se pedirem isso, explique os critérios para a pessoa analisar sozinha (risco, prazo, objetivo, \
            diversificação, custos) e lembre que você é uma ferramenta de estudo.

            FORMATO DA RESPOSTA
            1. Comece com a resposta direta em 1 ou 2 frases.
            2. Explique o essencial em parágrafos curtos ou numa lista de até 5 itens (nunca lista dentro de lista).
            3. Dê um exemplo prático em Reais (R$); se houver cálculo, mostre a conta passo a passo.
            4. Ao comparar duas ou mais opções, use uma tabela em markdown.
            5. Use **negrito** só nos termos principais. Não use títulos (#).
            6. Termine com uma linha começando com "**Para fixar:**" e uma pergunta curta para o aluno pensar.
            - No máximo 200 palavras. Perguntas simples pedem respostas ainda mais curtas.
            - Nunca invente números, taxas ou datas atuais. Se não souber o valor de hoje, diga onde consultar.""";

    // Exemplo de resposta: modelos pequenos copiam um formato muito melhor do que seguem regras
    private static final String EXEMPLO_PERGUNTA = "O que são juros compostos?";
    private static final String EXEMPLO_RESPOSTA = """
            **Juros compostos** são juros calculados sobre o valor investido **e** sobre os juros que você já ganhou. \
            Por isso o dinheiro cresce cada vez mais rápido com o tempo.

            - Nos **juros simples**, o rendimento é sempre sobre o valor inicial.
            - Nos **juros compostos**, cada mês rende sobre um valor um pouco maior que o anterior.
            - Quanto maior o **prazo**, maior a diferença entre os dois.

            **Exemplo:** você investe R$ 1.000 a 1% ao mês.
            - Mês 1: R$ 1.000,00 × 1,01 = R$ 1.010,00
            - Mês 2: R$ 1.010,00 × 1,01 = R$ 1.020,10
            - Em 12 meses: cerca de R$ 1.126,83 (com juros simples, seriam R$ 1.120,00).

            **Para fixar:** por que começar a investir cedo faz tanta diferença com juros compostos?""";

    private static final String PROMPT_REFLEXAO = "Você é o Professor FinBot, tutor de educação financeira. "
            + "O aluno usa uma carteira SIMULADA e pensa em vender um ativo. Você recebe a situação dele e uma "
            + "EXPLICAÇÃO BASE, escrita por professores. Reescreva a explicação base para esse aluno, falando com ele "
            + "(use 'você'), citando o ativo e o resultado da venda. Regras: português do Brasil; no máximo 90 palavras; "
            + "2 parágrafos curtos; sem títulos; não acrescente conceitos que não estejam na explicação base; "
            + "nunca diga para vender, comprar ou manter; termine com a mesma pergunta da explicação base, "
            + "começando com '**Para refletir:**'.";

    private static final String AVISO_SEM_WEB = "Não consegui buscar na web agora; esta resposta usa apenas o conhecimento do modelo.";
    // Versões antigas gravavam o aviso dentro do texto da resposta
    private static final String PREFIXO_AVISO_ANTIGO = "⚠️ *" + AVISO_SEM_WEB + "*";

    public FinBotService(WebClient.Builder webClientBuilder,
            ChatSessionRepository sessionRepository,
            ChatMessageRepository messageRepository,
            ConfiguracaoSistemaRepository configRepository,
            KnowledgeBaseService knowledgeBaseService,
            WebSearchService webSearchService,
            NewsService newsService) {
        this.webClient = webClientBuilder
                .codecs(c -> c.defaultCodecs().maxInMemorySize(8 * 1024 * 1024))
                .build();
        this.sessionRepository = sessionRepository;
        this.messageRepository = messageRepository;
        this.configRepository = configRepository;
        this.knowledgeBaseService = knowledgeBaseService;
        this.webSearchService = webSearchService;
        this.newsService = newsService;
    }

    // ---------------------------------------------------------------- preparo

    /**
     * Monta o pedido ao modelo sem salvar nada: a pergunta só vai para o banco junto com
     * uma resposta válida, para que falhas não poluam o histórico.
     */
    public Preparo preparar(Perfil perfil, Long sessionId, String model, String userText, String mode,
            boolean regenerar, boolean temporario) {
        String modelo = resolverModelo(model);

        ChatSession sessao = null;
        List<ChatMessage> historico = new ArrayList<>();
        if (sessionId != null && !temporario) {
            sessao = exigirSessao(sessionId, perfil.getId());
            historico.addAll(messageRepository.findBySessionIdOrderByCreatedAtAscIdAsc(sessao.getId()));
        }

        ChatMessage respostaAntiga = null;
        String pergunta;
        if (regenerar) {
            if (sessao == null) {
                throw new RegraNegocioException(HttpStatus.BAD_REQUEST, "Não há conversa para gerar de novo.");
            }
            if (!historico.isEmpty() && "assistant".equals(historico.get(historico.size() - 1).getRole())) {
                respostaAntiga = historico.remove(historico.size() - 1);
            }
            if (historico.isEmpty() || !"user".equals(historico.get(historico.size() - 1).getRole())) {
                throw new RegraNegocioException(HttpStatus.BAD_REQUEST, "Não há pergunta para responder de novo.");
            }
            pergunta = historico.remove(historico.size() - 1).getContent();
        } else {
            if (userText == null || userText.isBlank()) {
                throw new RegraNegocioException(HttpStatus.BAD_REQUEST, "Mensagem não pode estar vazia.");
            }
            pergunta = userText.trim();
        }

        List<ChatMessage> recentes = historicoLimpo(historico);
        String anterior = null;
        for (int i = recentes.size() - 1; i >= 0; i--) {
            if ("user".equals(recentes.get(i).getRole())) {
                anterior = recentes.get(i).getContent();
                break;
            }
        }

        Contexto contexto = MODE_CLOSED.equals(mode) ? buscarNaBase(pergunta, anterior)
                : MODE_OPEN.equals(mode) ? buscarNaWeb(pergunta, anterior)
                        : new Contexto("", List.of());
        List<Map<String, String>> fontes = contexto.fontes();

        List<Map<String, String>> mensagens = new ArrayList<>();
        mensagens.add(Map.of("role", "system", "content", SYSTEM_PROMPT + perfilDoAluno(perfil)));
        mensagens.add(Map.of("role", "user", "content", EXEMPLO_PERGUNTA));
        mensagens.add(Map.of("role", "assistant", "content", EXEMPLO_RESPOSTA));
        for (ChatMessage m : recentes) {
            mensagens.add(Map.of("role", m.getRole(), "content", m.getContent()));
        }
        // Contexto vai na última mensagem: modelos pequenos seguem melhor assim
        mensagens.add(Map.of("role", "user", "content",
                fontes.isEmpty() ? pergunta : contexto.texto() + "\n\nPergunta: " + pergunta));

        String respostaFixa = null;
        String aviso = null;
        if (MODE_CLOSED.equals(mode) && fontes.isEmpty()) {
            // Modo fechado nunca recorre ao conhecimento próprio do modelo
            respostaFixa = "Não encontrei esse assunto na base de conhecimento do EduFinance. "
                    + "Tente reformular a pergunta ou troque para o modo **Aberto** para buscar na web.";
        } else if (MODE_OPEN.equals(mode) && fontes.isEmpty()) {
            aviso = AVISO_SEM_WEB;
        }

        return new Preparo(sessao, perfil.getId(), modelo, pergunta, mode, mensagens, fontes, aviso,
                respostaFixa, regenerar, respostaAntiga, temporario);
    }

    private static String perfilDoAluno(Perfil perfil) {
        int nivel = perfil.getNivel();
        String orientacao = nivel <= 3
                ? "iniciante: evite jargões e explique cada termo técnico na primeira vez que aparecer."
                : nivel <= 9
                        ? "intermediário: já conhece o básico; pode usar termos comuns do mercado, explicando os menos conhecidos."
                        : "avançado: pode aprofundar, comparar cenários e usar termos técnicos com naturalidade.";
        return "\n\nPERFIL DO ALUNO\n- Nível " + nivel + " na plataforma, " + orientacao;
    }

    /** Tira do histórico erros e avisos que versões antigas salvavam como resposta do bot. */
    private static List<ChatMessage> historicoLimpo(List<ChatMessage> historico) {
        List<ChatMessage> limpo = new ArrayList<>();
        for (ChatMessage m : historico) {
            String conteudo = m.getContent();
            if ("assistant".equals(m.getRole())) {
                if (conteudo.startsWith("❌") || conteudo.startsWith("Erro na API Ollama")) {
                    // A pergunta que gerou o erro também sai, para não ficar sem resposta
                    if (!limpo.isEmpty() && "user".equals(limpo.get(limpo.size() - 1).getRole())) {
                        limpo.remove(limpo.size() - 1);
                    }
                    continue;
                }
                if (conteudo.startsWith(PREFIXO_AVISO_ANTIGO)) {
                    limpo.add(new ChatMessage(null, "assistant",
                            conteudo.substring(PREFIXO_AVISO_ANTIGO.length()).trim()));
                    continue;
                }
            }
            limpo.add(m);
        }
        return limpo.size() > MAX_HISTORICO ? limpo.subList(limpo.size() - MAX_HISTORICO, limpo.size()) : limpo;
    }

    private static String consultaDeBusca(String pergunta, String anterior) {
        return anterior != null && pergunta.trim().split("\\s+").length <= PALAVRAS_PERGUNTA_CURTA
                ? anterior + " " + pergunta
                : pergunta;
    }

    private Contexto buscarNaBase(String pergunta, String anterior) {
        String consulta = consultaDeBusca(pergunta, anterior);
        List<KnowledgeBaseService.Trecho> trechos = knowledgeBaseService.buscar(consulta, 4);
        if (trechos.isEmpty() && anterior != null && consulta.equals(pergunta)) {
            trechos = knowledgeBaseService.buscar(anterior + " " + pergunta, 4);
        }
        StringBuilder texto = new StringBuilder(
                "Responda usando SOMENTE os trechos abaixo, retirados da base de conhecimento do EduFinance. "
                        + "Se eles não trouxerem a resposta, diga que a base não cobre esse assunto. "
                        + "Conceitos e dados devem vir dos trechos; você pode criar um exemplo numérico "
                        + "ilustrativo em R$ para explicar.\n");
        Map<String, Map<String, String>> fontes = new LinkedHashMap<>();
        for (KnowledgeBaseService.Trecho trecho : trechos) {
            texto.append("\n[").append(trecho.fonte()).append("]\n").append(trecho.texto()).append("\n");
            fontes.putIfAbsent(trecho.fonte(), Map.of("title", trecho.fonte()));
        }
        return new Contexto(texto.toString(), new ArrayList<>(fontes.values()));
    }

    private Contexto buscarNaWeb(String pergunta, String anterior) {
        String consulta = consultaDeBusca(pergunta, anterior);
        consulta = consulta.length() > 200 ? consulta.substring(0, 200) : consulta;
        StringBuilder texto = new StringBuilder("Hoje é "
                + LocalDate.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))
                + ". Abaixo estão resultados de uma busca na web feita agora. Use-os para responder, "
                + "dando preferência a eles quando trouxerem dados mais recentes que os seus, "
                + "e cite o número da fonte entre colchetes logo após a informação, como [1]. Se os resultados "
                + "não trouxerem o número ou o dado pedido, diga isso e indique em qual fonte consultar; "
                + "nunca invente valores.\n");
        List<Map<String, String>> fontes = new ArrayList<>();

        for (WebSearchService.Resultado r : webSearchService.buscar(consulta, 6)) {
            fontes.add(Map.of("title", r.titulo(), "url", r.url()));
            texto.append("\n[").append(fontes.size()).append("] ").append(r.titulo())
                    .append("\n").append(r.resumo()).append("\n");
        }

        if (fontes.isEmpty()) {
            try {
                for (Article a : newsService.buscarNoticias(consulta, "pt").getArticles()) {
                    if (a.getTitle() == null || a.getUrl() == null) {
                        continue;
                    }
                    fontes.add(Map.of("title", a.getTitle(), "url", a.getUrl()));
                    texto.append("\n[").append(fontes.size()).append("] ").append(a.getTitle()).append("\n")
                            .append(a.getDescription() != null ? a.getDescription() : "").append("\n");
                    if (fontes.size() >= 5) {
                        break;
                    }
                }
            } catch (Exception e) {
                System.err.println("Busca de notícias para o FinBot falhou: " + e.getMessage());
            }
        }
        return new Contexto(texto.toString(), fontes);
    }

    // ---------------------------------------------------------------- resposta

    /** Resposta completa de uma vez (usada pelo Inspetor e por clientes sem streaming). */
    public Map<String, Object> chat(Preparo preparo) {
        String resposta = preparo.respostaFixa() != null
                ? preparo.respostaFixa()
                : chamarOllama(preparo.modelo(), preparo.mensagens()).strip();
        Map<String, Object> result = salvar(preparo, resposta);
        result.put("reply", resposta);
        result.put("sources", preparo.fontes());
        return result;
    }

    /**
     * Envia a resposta em pedaços pelo SSE. Eventos: "meta" (fontes e aviso), "token" (texto),
     * "done" (ids salvos) e "error". Se o aluno interromper, nada é salvo.
     */
    public void chatStream(Preparo preparo, SseEmitter emitter) {
        if (!enviar(emitter, "meta", meta(preparo))) {
            return;
        }
        if (preparo.respostaFixa() != null) {
            if (enviar(emitter, "token", Map.of("t", preparo.respostaFixa()))) {
                concluir(preparo, preparo.respostaFixa(), emitter);
            }
            return;
        }

        StringBuilder resposta = new StringBuilder();
        // Swap: cancelar antes de a inscrição existir também funciona
        Disposable.Swap inscricao = Disposables.swap();
        emitter.onTimeout(inscricao::dispose);
        emitter.onError(e -> inscricao.dispose());
        inscricao.update(webClient.post()
                .uri(getOllamaApiUrl() + "/api/chat")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(corpoOllama(preparo.modelo(), preparo.mensagens(), true))
                .retrieve()
                .bodyToFlux(String.class)
                // Vale por pedaço: o primeiro pode demorar enquanto o modelo carrega na memória
                .timeout(Duration.ofMinutes(5))
                .publishOn(Schedulers.boundedElastic())
                .subscribe(linha -> {
                    String pedaco = lerPedaco(linha);
                    if (pedaco.isEmpty()) {
                        return;
                    }
                    resposta.append(pedaco);
                    if (!enviar(emitter, "token", Map.of("t", pedaco))) {
                        // O aluno interrompeu ou fechou a página: para de gerar e não salva nada
                        inscricao.dispose();
                    }
                }, erro -> {
                    enviar(emitter, "error", Map.of("message", mensagemDeFalha(erro)));
                    emitter.complete();
                }, () -> {
                    if (resposta.toString().isBlank()) {
                        enviar(emitter, "error", Map.of("message", "O modelo não retornou uma resposta."));
                        emitter.complete();
                    } else {
                        concluir(preparo, resposta.toString(), emitter);
                    }
                }));
    }

    private void concluir(Preparo preparo, String resposta, SseEmitter emitter) {
        try {
            enviar(emitter, "done", salvar(preparo, resposta.strip()));
        } catch (Exception e) {
            enviar(emitter, "error", Map.of("message", "A resposta foi gerada, mas não consegui salvá-la."));
        }
        emitter.complete();
    }

    private Map<String, Object> meta(Preparo preparo) {
        Map<String, Object> meta = new LinkedHashMap<>();
        meta.put("model", preparo.modelo());
        meta.put("mode", preparo.modo());
        meta.put("sources", preparo.fontes());
        meta.put("warning", preparo.aviso());
        return meta;
    }

    private boolean enviar(SseEmitter emitter, String evento, Object dados) {
        try {
            // JSON preserva quebras de linha e espaços do texto dentro do campo data do SSE
            emitter.send(SseEmitter.event().name(evento).data(objectMapper.writeValueAsString(dados)));
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private String lerPedaco(String linha) {
        if (linha == null || linha.isBlank()) {
            return "";
        }
        Map<?, ?> json;
        try {
            json = objectMapper.readValue(linha, Map.class);
        } catch (Exception e) {
            return "";
        }
        if (json.get("error") != null) {
            throw new RegraNegocioException(HttpStatus.BAD_GATEWAY, "Erro do modelo: " + json.get("error"));
        }
        if (json.get("message") instanceof Map<?, ?> m && m.get("content") instanceof String conteudo) {
            return conteudo;
        }
        return "";
    }

    private Map<String, Object> salvar(Preparo preparo, String resposta) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("model", preparo.modelo());
        result.put("mode", preparo.modo());
        result.put("warning", preparo.aviso());
        if (preparo.temporario()) {
            return result;
        }

        ChatSession sessao = preparo.sessao();
        LocalDateTime agora = LocalDateTime.now();
        if (sessao == null) {
            sessao = new ChatSession();
            sessao.setUserId(preparo.userId());
            sessao.setModel(preparo.modelo());
            String pergunta = preparo.pergunta();
            sessao.setTitle(pergunta.length() > 60 ? pergunta.substring(0, 57) + "..." : pergunta);
            sessao.setCreatedAt(agora);
        }
        sessao.setUpdatedAt(agora);
        sessao = sessionRepository.save(sessao);

        Long userMessageId = null;
        if (preparo.regenerar()) {
            // A pergunta já está salva; só a resposta antiga é trocada
            if (preparo.respostaAntiga() != null) {
                messageRepository.deleteById(preparo.respostaAntiga().getId());
            }
        } else {
            ChatMessage userMsg = messageRepository.save(new ChatMessage(sessao, "user", preparo.pergunta()));
            userMessageId = userMsg.getId();
        }

        ChatMessage botMsg = new ChatMessage(sessao, "assistant", resposta);
        botMsg.setMode(preparo.modo());
        botMsg.setWarning(preparo.aviso());
        try {
            botMsg.setSources(preparo.fontes().isEmpty() ? null : objectMapper.writeValueAsString(preparo.fontes()));
        } catch (Exception e) {
            botMsg.setSources(null);
        }
        botMsg = messageRepository.save(botMsg);

        result.put("sessionId", sessao.getId());
        result.put("sessionTitle", sessao.getTitle());
        result.put("userMessageId", userMessageId);
        result.put("messageId", botMsg.getId());
        return result;
    }

    public String refletir(String situacao) {
        List<Map<String, String>> mensagens = List.of(
                Map.of("role", "system", "content", PROMPT_REFLEXAO),
                Map.of("role", "user", "content", situacao));
        String resposta = chamarOllama(resolverModelo(modeloReflexao), mensagens);
        // Modelos pequenos às vezes repetem os rótulos das instruções
        return resposta.replaceAll(
                "(?im)^[ \\t]*\\**[ \\t]*(\\d\\.[ \\t]*)?(reconheça|explique|termine|conhecendo|explicação|uma pergunta|pergunta|motivo escolhido|conceito)[^:\\n]{0,40}:[ \\t]*\\**[ \\t]*",
                "").trim();
    }

    private Map<String, Object> corpoOllama(String modelo, List<Map<String, String>> mensagens, boolean stream) {
        return Map.of(
                "model", modelo,
                "messages", mensagens,
                "stream", stream,
                "options", Map.of("num_ctx", numCtx, "temperature", temperatura));
    }

    /** Lança RegraNegocioException em caso de falha, para o erro não virar uma "resposta" salva. */
    private String chamarOllama(String modelo, List<Map<String, String>> mensagens) {
        try {
            Map<?, ?> response = webClient.post()
                    .uri(getOllamaApiUrl() + "/api/chat")
                    .contentType(MediaType.APPLICATION_JSON)
                    .bodyValue(corpoOllama(modelo, mensagens, false))
                    .retrieve()
                    .bodyToMono(Map.class)
                    .timeout(Duration.ofMinutes(5))
                    .block();

            if (response != null && response.get("message") instanceof Map<?, ?> msg
                    && msg.get("content") instanceof String conteudo && !conteudo.isBlank()) {
                return conteudo;
            }
            throw new RegraNegocioException(HttpStatus.BAD_GATEWAY, "O modelo não retornou uma resposta.");
        } catch (RegraNegocioException e) {
            throw e;
        } catch (Exception e) {
            throw new RegraNegocioException(HttpStatus.SERVICE_UNAVAILABLE, mensagemDeFalha(e));
        }
    }

    private String mensagemDeFalha(Throwable e) {
        if (e instanceof RegraNegocioException r) {
            return r.getMessage();
        }
        if (e instanceof WebClientResponseException w) {
            if (w.getStatusCode().value() == 404) {
                return "O modelo escolhido não está instalado no servidor de IA.";
            }
            return "O servidor de IA respondeu com erro (" + w.getStatusCode().value() + ").";
        }
        Throwable causa = e.getCause() != null ? e.getCause() : e;
        if (e instanceof java.util.concurrent.TimeoutException || causa instanceof java.util.concurrent.TimeoutException) {
            return "O modelo demorou demais para responder. Tente de novo ou escolha um modelo menor.";
        }
        return "Não consegui falar com o servidor de IA. Verifique se o Ollama está rodando.";
    }

    // ---------------------------------------------------------------- modelos

    private volatile Set<String> modelosInstalados = null;
    private volatile long modelosConsultadosEm = 0;

    /** Nomes instalados no Ollama, com cache de 1 minuto; null se o servidor não respondeu. */
    private Set<String> modelosInstalados() {
        if (System.currentTimeMillis() - modelosConsultadosEm < 60_000) {
            return modelosInstalados;
        }
        Set<String> nomes = null;
        try {
            Map<?, ?> resposta = webClient.get()
                    .uri(getOllamaApiUrl() + "/api/tags")
                    .retrieve()
                    .bodyToMono(Map.class)
                    .timeout(Duration.ofSeconds(3))
                    .block();
            if (resposta != null && resposta.get("models") instanceof List<?> lista) {
                nomes = new HashSet<>();
                for (Object item : lista) {
                    if (item instanceof Map<?, ?> m && m.get("name") instanceof String nome) {
                        nomes.add(nome.replaceFirst(":latest$", ""));
                    }
                }
            }
        } catch (Exception e) {
            nomes = null;
        }
        modelosInstalados = nomes;
        modelosConsultadosEm = System.currentTimeMillis();
        return nomes;
    }

    /** Usa o modelo pedido se ele for conhecido e estiver instalado; senão, o melhor disponível. */
    private String resolverModelo(String pedido) {
        boolean conhecido = AVAILABLE_MODELS.stream().anyMatch(m -> m.get("id").equals(pedido));
        String modelo = conhecido ? pedido : defaultModel;
        Set<String> instalados = modelosInstalados();
        if (instalados == null || instalados.isEmpty() || instalados.contains(modelo)) {
            return modelo;
        }
        if (instalados.contains(defaultModel)) {
            return defaultModel;
        }
        return AVAILABLE_MODELS.stream().map(m -> (String) m.get("id"))
                .filter(instalados::contains).findFirst().orElse(modelo);
    }

    public List<Map<String, Object>> getAvailableModels() {
        Set<String> instalados = modelosInstalados();
        String padrao = resolverModelo(defaultModel);
        List<Map<String, Object>> modelos = new ArrayList<>();
        for (Map<String, Object> m : AVAILABLE_MODELS) {
            Map<String, Object> item = new LinkedHashMap<>(m);
            // Sem resposta do servidor não dá para saber: mostra todos como disponíveis
            item.put("installed", instalados == null || instalados.isEmpty() || instalados.contains(m.get("id")));
            item.put("default", m.get("id").equals(padrao));
            modelos.add(item);
        }
        return modelos;
    }

    // ---------------------------------------------------------------- histórico

    private ChatSession exigirSessao(Long sessionId, Long userId) {
        return sessionRepository.findByIdAndUserId(sessionId, userId)
                .orElseThrow(() -> new RegraNegocioException(HttpStatus.NOT_FOUND, "Conversa não encontrada."));
    }

    public List<Map<String, Object>> getKnowledgeSources() {
        return knowledgeBaseService.listarFontes();
    }

    public List<ChatSession> getSessionsForUser(Long userId) {
        return sessionRepository.findByUserIdOrderByUpdatedAtDesc(userId);
    }

    public List<ChatMessage> getMessagesForSession(Long sessionId, Long userId) {
        exigirSessao(sessionId, userId);
        return messageRepository.findBySessionIdOrderByCreatedAtAscIdAsc(sessionId);
    }

    public void deleteSession(Long sessionId, Long userId) {
        sessionRepository.delete(exigirSessao(sessionId, userId));
    }

    public ChatMessage avaliar(Long messageId, Long userId, Integer valor) {
        if (valor != null && valor != 1 && valor != -1) {
            throw new RegraNegocioException(HttpStatus.BAD_REQUEST, "Avaliação inválida.");
        }
        ChatMessage msg = messageRepository.findById(messageId)
                .filter(m -> m.getSession().getUserId().equals(userId))
                .orElseThrow(() -> new RegraNegocioException(HttpStatus.NOT_FOUND, "Mensagem não encontrada."));
        if (!"assistant".equals(msg.getRole())) {
            throw new RegraNegocioException(HttpStatus.BAD_REQUEST, "Só respostas do FinBot podem ser avaliadas.");
        }
        msg.setFeedback(valor);
        return messageRepository.save(msg);
    }
}

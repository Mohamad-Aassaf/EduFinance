package com.edufinance.backend.service;

import com.edufinance.backend.model.CompreensaoSecao;
import com.edufinance.backend.model.Perfil;
import com.edufinance.backend.repository.CompreensaoSecaoRepository;
import com.edufinance.backend.repository.PerfilRepository;
import com.edufinance.backend.service.BoasVindasService.Ideia;
import com.edufinance.backend.service.BoasVindasService.PerguntaAberta;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;

// O FinBot explica cada seção com um texto-base escrito pelos autores e confere se o aluno entendeu
@Service
public class CompreensaoService {

    public record Secao(String id, String titulo, List<String> explicacao, PerguntaAberta pergunta) {
    }

    public static final int XP_POR_SECAO = 10;
    public static final int NOTA_MINIMA = 6;

    private static final List<Secao> SECOES = List.of(
            new Secao("dashboard", "Dashboard", List.of(
                    "Este é o seu painel. Ele mostra o seu **nível**, o **XP** (pontos que você ganha ao concluir aulas), o seu progresso na trilha e a sua **ofensiva**: quantos dias seguidos você estudou.",
                    "A ofensiva existe por um motivo: educação financeira é, antes de tudo, **hábito**. Guardar um pouco todo mês vale mais do que guardar muito de vez em quando, e estudar um pouco todo dia funciona do mesmo jeito.",
                    "Pequenas ações repetidas viram resultados grandes com o tempo, exatamente como os juros compostos que você vai ver no Simulador."),
                    new PerguntaAberta(
                            "Por que manter a ofensiva, estudando um pouco todo dia, ajuda na sua vida financeira?",
                            "hábito, constância ou estudo de finanças",
                            "Porque educação financeira depende de hábito: assim como poupar um pouco todo mês, estudar um pouco "
                                    + "todo dia cria constância, e pequenas ações repetidas geram grandes resultados ao longo do tempo, "
                                    + "como acontece com os juros compostos.",
                            List.of(
                                    new Ideia("habito", "estudar todo dia cria hábito, constância ou disciplina", "criar hábito e constância"),
                                    new Ideia("pequenas", "pequenas ações repetidas somam grandes resultados com o tempo", "pequenas ações somam muito com o tempo"),
                                    new Ideia("comparacao", "isso se parece com poupar ou investir regularmente, ou com juros compostos", "a comparação com poupar todo mês")))),
            new Secao("trilha", "Trilha de Aprendizado", List.of(
                    "A trilha é o caminho de aulas do EduFinance. Cada aula tem um texto curto, um exemplo do dia a dia e um **quiz** no final. Acertando, você ganha XP e libera a próxima aula.",
                    "A ordem não é por acaso: primeiro vêm os **fundamentos** (juros e inflação), depois o **planejamento** (orçamento e reserva de emergência) e só então os **investimentos**.",
                    "É por isso que algumas seções começam trancadas. O Mercado, por exemplo, só abre depois que você entende orçamento, reserva de emergência e a diferença entre renda fixa e variável. Investir sem essa base é o caminho mais curto para perder dinheiro."),
                    new PerguntaAberta(
                            "Por que a trilha só libera o Mercado depois das aulas de planejamento e de renda fixa e variável?",
                            "investimentos, planejamento ou aprendizado antes de investir",
                            "Porque antes de investir é preciso organizar o orçamento e ter uma reserva de emergência, e entender a "
                                    + "diferença de risco entre renda fixa e renda variável. Investir sem esse conhecimento aumenta a "
                                    + "chance de tomar decisões ruins e perder dinheiro.",
                            List.of(
                                    new Ideia("base", "é preciso organizar o orçamento ou ter uma reserva de emergência antes de investir", "orçamento e reserva antes de investir"),
                                    new Ideia("risco", "é preciso entender o risco ou a diferença entre renda fixa e renda variável", "entender o risco de cada investimento"),
                                    new Ideia("perder", "investir sem conhecimento leva a decisões ruins ou a perder dinheiro", "evitar perdas por falta de conhecimento")))),
            new Secao("simulador", "Simulador", List.of(
                    "O Simulador mostra o poder dos **juros compostos**. Você informa quanto vai investir no início, quanto vai depositar por mês (o **aporte**), a taxa de juros e o prazo.",
                    "Nos juros compostos, os juros de cada mês passam a render juros também. Por isso o gráfico parece uma curva que fica cada vez mais inclinada: no começo cresce devagar, depois acelera. Quanto mais **tempo**, maior o efeito.",
                    "As taxas da Selic, do CDI e da poupança vêm do Banco Central, então a projeção parte de valores reais. No modo **Meta**, o simulador faz a conta ao contrário: diz quanto investir por mês para chegar a um valor."),
                    new PerguntaAberta(
                            "No Simulador, o que acontece com o valor final se você aumentar o prazo, mantendo o mesmo aporte? Por quê?",
                            "juros, rendimento ou crescimento do dinheiro",
                            "O valor final cresce, e cada vez mais rápido, porque nos juros compostos os juros de cada mês passam a "
                                    + "render juros também. Quanto mais tempo o dinheiro fica aplicado, maior o efeito dos juros sobre juros.",
                            List.of(
                                    new Ideia("cresce", "o valor final aumenta", "o valor final aumenta"),
                                    new Ideia("juros", "os juros rendem sobre os juros acumulados, ou cita juros compostos", "juros sobre juros"),
                                    new Ideia("tempo", "o tempo potencializa o crescimento, ou o valor cresce cada vez mais rápido", "o tempo acelera o crescimento")))),
            new Secao("mercado", "Mercado", List.of(
                    "No Mercado você investe os seus R$ 100 mil virtuais com **cotações reais**. Há três tipos de ativo: **ações** (um pedaço de uma empresa), **fundos imobiliários** (que investem em imóveis e pagam rendimentos mensais) e **criptomoedas**.",
                    "Todos são de **renda variável**: o preço muda o tempo todo conforme a oferta, a procura e os resultados da empresa. Você pode ganhar ou perder dinheiro, e ninguém sabe o preço de amanhã.",
                    "Já na **renda fixa** você empresta dinheiro (ao governo ou a um banco) e as regras de rendimento são combinadas antes, com muito menos oscilação. Antes de comprar, leia a ficha do ativo e veja os alertas de diversificação."),
                    new PerguntaAberta(
                            "Qual é a diferença entre comprar uma ação e investir em renda fixa?",
                            "ações, renda fixa, renda variável ou investimentos",
                            "Ao comprar uma ação você vira sócio de uma empresa, e o preço varia todo dia conforme a oferta, a procura "
                                    + "e os resultados dela, então pode dar lucro ou prejuízo. Na renda fixa você empresta dinheiro e as "
                                    + "regras de rendimento são definidas antes, com risco e oscilação menores.",
                            List.of(
                                    new Ideia("socio", "comprar uma ação é virar sócio ou dono de um pedaço de uma empresa", "ação é ser sócio de uma empresa"),
                                    new Ideia("oscila", "o preço da ação varia e pode dar prejuízo", "o preço da ação varia"),
                                    new Ideia("regras", "na renda fixa você empresta dinheiro ou o rendimento é combinado antes", "na renda fixa o rendimento é combinado antes"),
                                    new Ideia("risco", "a renda fixa tem risco ou oscilação menor", "a renda fixa tem risco menor")))),
            new Secao("carteira", "Carteira", List.of(
                    "A Carteira mostra tudo o que você comprou. O **preço médio (PM)** é quanto você pagou, em média, por unidade; comparando com o preço atual, você vê o lucro ou o prejuízo de cada ativo.",
                    "Lucro ou prejuízo só viram reais quando você **vende**. Até lá, eles estão no papel e podem mudar.",
                    "A **Saúde da carteira** avalia a diversificação: concentrar muito dinheiro em um ativo, ou só em um setor, aumenta o risco. Dividir entre empresas e setores diferentes faz um resultado ruim pesar menos no total."),
                    new PerguntaAberta(
                            "Por que não é uma boa ideia colocar todo o dinheiro em um único ativo?",
                            "investimentos, risco ou diversificação",
                            "Porque se esse ativo cair, todo o patrimônio cai junto. Dividir o dinheiro entre ativos e setores diferentes, "
                                    + "a diversificação, reduz o risco, já que um resultado ruim isolado pesa menos no total.",
                            List.of(
                                    new Ideia("cai", "se o único ativo cair, todo o dinheiro cai junto", "se ele cair, tudo cai junto"),
                                    new Ideia("diversificar", "o certo é dividir o dinheiro entre vários ativos, ou cita diversificação", "diversificar entre ativos"),
                                    new Ideia("reduz", "dividir reduz o risco ou faz uma perda pesar menos", "diversificar reduz o risco")))),
            new Secao("noticias", "Notícias", List.of(
                    "As notícias mostram o que está acontecendo na economia. Alguns assuntos mexem diretamente com os seus investimentos: a **Selic** (a taxa básica de juros), a **inflação** e o **câmbio**.",
                    "Quando a Selic sobe, a renda fixa passa a render mais, e muita gente tira dinheiro da bolsa. O crédito também fica mais caro, o que pode reduzir o lucro das empresas.",
                    "Cuidado com o **efeito manada**: sair comprando ou vendendo porque todo mundo está fazendo. Muitas vezes, quando a notícia chega até você, o preço já reagiu."),
                    new PerguntaAberta(
                            "Se sair a notícia de que a Selic vai subir, o que tende a acontecer com a renda fixa e com a bolsa?",
                            "Selic, juros, renda fixa ou bolsa de valores",
                            "A renda fixa atrelada à Selic e ao CDI passa a render mais, e a bolsa tende a cair, porque os "
                                    + "investimentos seguros ficam mais atrativos e o crédito mais caro reduz o lucro das empresas.",
                            List.of(
                                    new Ideia("fixa", "a renda fixa passa a render mais", "a renda fixa rende mais"),
                                    new Ideia("bolsa", "a bolsa ou as ações tendem a cair", "a bolsa tende a cair"),
                                    new Ideia("motivo", "o dinheiro migra para a renda fixa, ou o crédito caro reduz o lucro das empresas", "o porquê: dinheiro migra e crédito encarece")))),
            new Secao("ranking", "Ranking", List.of(
                    "O ranking compara o seu XP com o de outros alunos da sua cidade, do seu estado, do país ou de um grupo de amigos. Também dá para classificar pelo **saldo**.",
                    "Uma competição saudável ajuda a manter o ritmo. Mas atenção ao ranking por saldo: um saldo alto pode vir de uma aposta arriscada que deu certo por **sorte**.",
                    "No mundo real, um bom investimento não é só o que rendeu mais: ele considera o **risco** assumido, o prazo e o objetivo de cada pessoa."),
                    new PerguntaAberta(
                            "No ranking por saldo, quem está em 1º lugar fez necessariamente os melhores investimentos? Explique.",
                            "investimentos, risco ou resultado",
                            "Não necessariamente: um saldo alto pode vir de uma aposta arriscada que deu certo por sorte. Um bom "
                                    + "investimento considera o risco assumido, o prazo e o objetivo, não só o resultado.",
                            List.of(
                                    new Ideia("nao", "não necessariamente, ou o resultado pode ter vindo de sorte", "não necessariamente: pode ser sorte"),
                                    new Ideia("risco", "é preciso considerar o risco que a pessoa correu", "considerar o risco"),
                                    new Ideia("objetivo", "é preciso considerar o prazo ou o objetivo do investimento", "considerar prazo e objetivo")))),
            new Secao("historico", "Histórico", List.of(
                    "O Histórico guarda as suas **operações** no Mercado, as suas **simulações** e as conversas com o FinBot.",
                    "Revisar as decisões passadas é uma das melhores formas de aprender: dá para ver o que deu certo, o que deu errado e perceber padrões, como vender sempre que o preço cai.",
                    "Na vida real, isso equivale a acompanhar o extrato: quem registra e revisa o que faz com o dinheiro controla melhor o orçamento."),
                    new PerguntaAberta(
                            "Por que vale a pena revisar o histórico das suas operações e simulações?",
                            "decisões financeiras, registros ou aprendizado",
                            "Para aprender com as decisões passadas: ver o que deu certo e o que deu errado, perceber padrões de "
                                    + "comportamento, como vender por medo, e acompanhar a evolução do patrimônio, assim como conferir "
                                    + "o extrato ajuda a controlar o orçamento.",
                            List.of(
                                    new Ideia("aprender", "serve para aprender com os erros e acertos ou com as decisões passadas", "aprender com as decisões passadas"),
                                    new Ideia("padroes", "ajuda a perceber padrões de comportamento ou emoções nas decisões", "perceber padrões de comportamento"),
                                    new Ideia("acompanhar", "ajuda a acompanhar a evolução do dinheiro ou a organizar as finanças", "acompanhar a evolução do dinheiro")))),
            new Secao("perfil", "Perfil", List.of(
                    "No Perfil ficam a sua foto, as suas conquistas e o **teste de perfil de investidor**.",
                    "O perfil pode ser **conservador** (prefere segurança), **moderado** (aceita algum risco) ou **arrojado** (aceita oscilações fortes em busca de mais retorno).",
                    "Conhecer o seu perfil ajuda a escolher investimentos compatíveis com quanto risco você aguenta. Assim você evita, por exemplo, vender tudo em pânico na primeira queda."),
                    new PerguntaAberta(
                            "Por que é importante conhecer o seu perfil de investidor?",
                            "perfil de investidor, risco ou escolha de investimentos",
                            "Porque ele mostra quanto risco você aceita correr e ajuda a escolher investimentos compatíveis com os seus "
                                    + "objetivos e prazos, evitando decisões das quais você se arrependa quando o mercado cair.",
                            List.of(
                                    new Ideia("risco", "o perfil mostra quanto risco a pessoa aceita ou aguenta", "saber quanto risco você aceita"),
                                    new Ideia("escolher", "ajuda a escolher investimentos adequados ou compatíveis", "escolher investimentos compatíveis"),
                                    new Ideia("panico", "evita arrependimento ou decisões por pânico quando o mercado cai", "evitar decisões por pânico")))));

    private final CompreensaoSecaoRepository repository;
    private final PerfilRepository perfilRepository;
    private final BoasVindasService avaliador;
    private final DesbloqueioService desbloqueioService;

    public CompreensaoService(CompreensaoSecaoRepository repository, PerfilRepository perfilRepository,
                              BoasVindasService avaliador, DesbloqueioService desbloqueioService) {
        this.desbloqueioService = desbloqueioService;
        this.repository = repository;
        this.perfilRepository = perfilRepository;
        this.avaliador = avaliador;
    }

    public List<Map<String, Object>> listar(Perfil perfil) {
        Map<String, CompreensaoSecao> feitas = new HashMap<>();
        repository.findByUsuarioId(perfil.getId()).forEach(c -> feitas.put(c.getSecao(), c));
        List<Map<String, Object>> lista = new ArrayList<>();
        for (Secao s : SECOES) {
            CompreensaoSecao feita = feitas.get(s.id());
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("secao", s.id());
            item.put("titulo", s.titulo());
            item.put("explicacao", s.explicacao());
            item.put("pergunta", s.pergunta().pergunta());
            item.put("concluida", feita != null);
            item.put("nota", feita == null ? null : feita.getNota());
            lista.add(item);
        }
        return lista;
    }

    public Map<String, Object> responder(Perfil perfil, String secaoId, String resposta) {
        Secao secao = SECOES.stream().filter(s -> s.id().equals(secaoId)).findFirst()
                .orElseThrow(() -> new RegraNegocioException(HttpStatus.NOT_FOUND, "Seção não encontrada."));
        desbloqueioService.exigir(perfil, secaoId);
        Map<String, Object> resultado = new LinkedHashMap<>(avaliador.avaliar(secao.pergunta(), resposta));

        Integer nota = (Integer) resultado.get("nota");
        boolean entendeu = nota == null || nota >= NOTA_MINIMA;
        boolean primeiraVez = repository.findByUsuarioIdAndSecao(perfil.getId(), secaoId).isEmpty();
        int xpGanho = 0;
        if (entendeu && primeiraVez) {
            CompreensaoSecao c = new CompreensaoSecao();
            c.setUsuarioId(perfil.getId());
            c.setSecao(secaoId);
            c.setNota(nota);
            c.setConcluidaEm(LocalDateTime.now());
            repository.save(c);
            // Sem a IA não há como confirmar o entendimento, então a seção conta como vista, mas sem XP
            if (nota != null) {
                xpGanho = XP_POR_SECAO;
                perfil.setXp(perfil.getXp() + xpGanho);
                perfil.setNivel(perfil.getXp() / 100 + 1);
                perfilRepository.save(perfil);
            }
        }
        resultado.put("entendeu", entendeu);
        resultado.put("notaMinima", NOTA_MINIMA);
        resultado.put("xpGanho", xpGanho);
        resultado.put("perfil", perfil);
        return resultado;
    }
}

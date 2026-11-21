<div align="center">

# 📈 EduFinance

**Aprenda a investir praticando, sem arriscar o seu dinheiro.**

Plataforma gamificada de educação financeira para jovens e iniciantes, com trilha de aulas,<br>
simulador de investimentos, mercado com cotações reais e um tutor de IA.

![Java](https://img.shields.io/badge/Java_21-ED8B00?style=for-the-badge&logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring_Boot_3.3-6DB33F?style=for-the-badge&logo=springboot&logoColor=white)
![React](https://img.shields.io/badge/React_19-20232A?style=for-the-badge&logo=react&logoColor=61DAFB)
![Tailwind CSS](https://img.shields.io/badge/Tailwind_4-0F172A?style=for-the-badge&logo=tailwindcss&logoColor=38BDF8)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL_16-316192?style=for-the-badge&logo=postgresql&logoColor=white)
![Docker](https://img.shields.io/badge/Docker-2496ED?style=for-the-badge&logo=docker&logoColor=white)
![Ollama](https://img.shields.io/badge/Ollama-000000?style=for-the-badge&logo=ollama&logoColor=white)

[Funcionalidades](#-funcionalidades) •
[Arquitetura](#-arquitetura) •
[Como rodar](#-como-rodar) •
[Equipe](#-equipe)

</div>

---

## 💡 Sobre o projeto

Boa parte dos conteúdos sobre investimentos é técnica demais para quem está começando. O EduFinance reúne, em um só lugar, **aulas curtas, prática simulada e um tutor de IA**, para que o estudante entenda um conceito e logo em seguida o aplique.

O projeto foi desenvolvido como **Trabalho de Conclusão de Curso** do curso Técnico em Desenvolvimento de Sistemas do **IFSul, Câmpus Sapucaia do Sul**.

> [!NOTE]
> Todo o dinheiro da plataforma é virtual. O EduFinance é uma ferramenta de estudo e não faz recomendação de investimentos.

## ✨ Funcionalidades

### 📚 Aprender

- **Trilha de aprendizado** com 16 aulas em 5 módulos: Fundamentos, Planejamento, Investimentos, Economia Global e Criptomoedas.
- **Quizzes corrigidos no servidor**, com a explicação da resposta certa.
- **Seções liberadas por progresso**: primeiro o aluno aprende o conceito, depois usa a ferramenta.

| Seção | Libera ao concluir |
|---|---|
| Ranking | O que é Educação Financeira? |
| Simulador e Histórico | Juros Simples vs. Juros Compostos |
| Mercado e Carteira | Renda Fixa vs. Renda Variável |
| Criptomoedas | O que são Criptomoedas |

### 🤖 Professor FinBot

- **Chat com IA local** (Ollama), com modo **Fechado** (só a base de conhecimento) e **Aberto** (busca na web, com fontes).
- **FinBot explica**: cada seção tem uma explicação e uma pergunta aberta para conferir se o aluno entendeu.
- **Correção com resposta de referência**: a IA apenas marca quais ideias aparecem na resposta, e a nota sai dessa contagem.
- **Reflexão antes de vender**: o FinBot pergunta o motivo da venda e explica o conceito ligado a ele, como aversão à perda ou efeito manada, sem decidir pelo aluno.
- **Modo inspetor**: explica qualquer elemento da tela.

### 💰 Praticar

- **Simulador** de juros compostos com taxas reais do Banco Central e modo **Meta**.
- **Mercado** com ações, fundos imobiliários e criptomoedas, usando R$ 100 mil virtuais.
- **Carteira** com preço médio, lucro ou prejuízo e nota de **saúde da carteira** (diversificação e risco).
- **Ficha do ativo** e alertas de concentração antes de cada compra.

### 🏆 Engajar

- **XP, níveis, medalhas e ofensiva** de dias seguidos.
- **Rankings** global, por país, estado, cidade e grupos com convite.
- **Personalização** com paletas de cores e modo escuro.
- **Notícias** de economia e finanças.

## 🏗️ Arquitetura

```mermaid
flowchart LR
    U([Estudante]) --> W["EduFinance Web<br/>React + Vite + Tailwind"]
    W -- "REST / JSON + JWT" --> S["EduFinance Server<br/>Spring Boot"]
    S --> D[("PostgreSQL")]
    S --> O["Ollama<br/>FinBot"]
    S --> A["APIs externas"]
    A --- B["Banco Central<br/>taxas"]
    A --- C["brapi e CoinGecko<br/>cotações"]
    A --- N["NewsAPI<br/>notícias"]
    W --> I["IBGE<br/>localidades"]
```

<details>
<summary><b>Diagramas do projeto</b></summary>

**Casos de uso**

![Diagrama de casos de uso](docs/diagramas/DiagramaUso.png)

**Modelo conceitual**

![Modelo conceitual](docs/diagramas/modelo-conceitual.png)

**Modelo lógico**

![Modelo lógico](docs/diagramas/modelo-logico.png)

</details>

### Tecnologias

| Camada | Tecnologias |
|---|---|
| **Frontend** | React 19, Vite, Tailwind CSS 4, ApexCharts, Lucide |
| **Backend** | Java 21, Spring Boot 3.3, Spring Security, Spring Data JPA, WebClient, JWT |
| **Banco de dados** | PostgreSQL 16 |
| **IA** | Ollama, com Llama 3.2 e Mistral 7B |
| **Dados externos** | Banco Central (SGS), brapi, CoinGecko, NewsAPI, IBGE |
| **Infraestrutura** | Docker, Docker Compose, Nginx |

## 🚀 Como rodar

**Pré-requisitos:** [Docker](https://www.docker.com/) e, para o FinBot, [Ollama](https://ollama.com/).

```bash
# 1. Clone o repositório
git clone https://github.com/Mohamad-Aassaf/EduFinance.git
cd EduFinance

# 2. Crie o arquivo de configuração e preencha os valores
cp .env.example .env

# 3. Baixe os modelos do FinBot
ollama pull llama3.2:1b
ollama pull mistral:7b

# 4. Suba a aplicação
docker compose up -d --build
```

| Serviço | Endereço |
|---|---|
| Plataforma | http://localhost:5173 |
| API | http://localhost:8080 |
| Documentação da API | http://localhost:8080/swagger-ui.html |

### Variáveis de ambiente

| Variável | Para que serve | Obrigatória |
|---|---|---|
| `FINBOT_ADMIN_PASSWORD` | Senha da conta `admin@edufinance.com` | Para ter administrador |
| `OLLAMA_API_URL` | Endereço do Ollama | Não |
| `NEWS_API_KEY` | Chave da [NewsAPI](https://newsapi.org/) | Para as notícias |
| `BRAPI_TOKEN` | Token da [brapi](https://brapi.dev/), libera FIIs e as demais ações | Não |
| `JWT_SECRET` | Chave dos logins, com 32 caracteres ou mais | Em produção |

Para publicar na nuvem, siga o guia [DEPLOY.md](DEPLOY.md) (Vercel + Render + Neon).

## 📁 Estrutura

```text
EduFinance/
├── src/main/java/.../backend   # API: config, controller, model, repository, service
├── src/main/resources          # Configuração e aulas extras da trilha
├── frontend/                   # Aplicação React
├── base-conhecimento/          # Documentos do modo Fechado do FinBot
├── docs/diagramas/             # Casos de uso e modelos do banco
├── docker/db/                  # Scripts de inicialização do banco
├── eduFinance.sql              # Esquema e dados iniciais
├── docker-compose.yml
└── render.yaml
```

## 👥 Equipe

<table>
  <tr>
    <td align="center">
      <a href="https://github.com/Mohamad-Aassaf">
        <img src="https://github.com/Mohamad-Aassaf.png" width="100" alt="Mohamad Assaf"/><br/>
        <b>Mohamad Assaf</b>
      </a>
    </td>
    <td align="center">
      <a href="https://github.com/YgorBDev">
        <img src="https://github.com/YgorBDev.png" width="100" alt="Ygor Bitencourt"/><br/>
        <b>Ygor Bitencourt</b>
      </a>
    </td>
  </tr>
</table>

## 📄 Licença

Distribuído sob a licença MIT. Veja [LICENSE](LICENSE).

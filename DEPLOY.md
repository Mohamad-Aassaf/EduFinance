# Publicar o EduFinance: Vercel + Render + Neon

| Parte | Serviço | O que roda |
|---|---|---|
| Frontend (React) | **Vercel** | O site que os alunos abrem |
| Backend (Spring Boot) | **Render** | A API, a partir do `Dockerfile` da raiz |
| Banco (PostgreSQL) | **Neon** | Os dados de usuários, lições, carteiras e rankings |
| IA (Ollama) | **Seu desktop** | O FinBot, exposto por um túnel da Cloudflare |

Ordem: **Neon → Render → Vercel → Ollama**. Cada etapa usa um endereço gerado na anterior.

Antes de começar, envie o código para o GitHub (`git push origin main`). Os três serviços leem o repositório de lá.

---

## 1. Banco de dados no Neon

1. Entre em [neon.tech](https://neon.tech) e crie um projeto.
   - **Região:** AWS US East 1 (N. Virginia), a mesma do backend no Render.
   - **Versão do Postgres:** 16.
2. No painel do projeto, clique em **Connect**. **Desmarque "Connection pooling"** e copie a string, que tem este formato:
   ```
   postgresql://USUARIO:SENHA@HOST/neondb?sslmode=require
   ```
3. Anote os três valores que o Render vai usar:
   - `SPRING_DATASOURCE_URL` = `jdbc:postgresql://HOST/neondb?sslmode=require`
   - `SPRING_DATASOURCE_USERNAME` = `USUARIO`
   - `SPRING_DATASOURCE_PASSWORD` = `SENHA`
4. Abra o **SQL Editor** do Neon e rode, nesta ordem:
   1. todo o conteúdo de [eduFinance.sql](eduFinance.sql), que cria as tabelas e insere as lições e perguntas;
   2. todo o conteúdo de [docker/db/02-reset-sequences.sql](docker/db/02-reset-sequences.sql), que acerta os contadores de ID.

   As tabelas que faltarem (chat, grupos, fotos…) o backend cria sozinho ao iniciar.

## 2. Backend no Render

1. Entre em [render.com](https://render.com) e conecte sua conta do GitHub.
2. Clique em **New → Blueprint** e escolha o repositório do EduFinance. O Render lê o [render.yaml](render.yaml) e monta o serviço `edufinance-api`.
3. Preencha as variáveis que ele pedir:

   | Variável | Valor |
   |---|---|
   | `SPRING_DATASOURCE_URL` | a URL JDBC do passo 1.3 |
   | `SPRING_DATASOURCE_USERNAME` | usuário do Neon |
   | `SPRING_DATASOURCE_PASSWORD` | senha do Neon |
   | `FINBOT_ADMIN_PASSWORD` | uma senha para o painel admin |
   | `OLLAMA_API_URL` | deixe `http://localhost:11434` por enquanto; o endereço certo entra no passo 4 |
   | `NEWS_API_KEY` | sua chave da [NewsAPI](https://newsapi.org/) |
   | `BRAPI_TOKEN` | token gratuito da [brapi](https://brapi.dev/) (libera FIIs e as demais ações) |

   A `JWT_SECRET` o Render gera sozinho. É ela que mantém os alunos logados quando o servidor reinicia.
4. Clique em **Apply**. O primeiro build leva de 5 a 10 minutos.
5. Quando terminar, anote o endereço do serviço (ex.: `https://edufinance-api.onrender.com`) e teste abrindo `https://edufinance-api.onrender.com/swagger-ui.html`. Se a documentação da API abrir, o backend está no ar e conectado ao banco.

## 3. Frontend na Vercel

1. Entre em [vercel.com](https://vercel.com), clique em **Add New → Project** e importe o repositório.
2. Configure:
   - **Root Directory:** `frontend`
   - **Framework Preset:** Vite (o [frontend/vercel.json](frontend/vercel.json) já define build e saída)
   - **Environment Variables:** `VITE_API_URL` = o endereço do Render, **sem barra no final**
     (ex.: `https://edufinance-api.onrender.com`)
3. Clique em **Deploy**. Em cerca de 1 minuto sai o link do site (ex.: `https://edufinance.vercel.app`). É esse link que você passa para a turma.

Se você mudar `VITE_API_URL` depois, faça um **Redeploy**. O valor entra no site na hora do build.

## 4. FinBot: Ollama do desktop

O Render roda na nuvem e não enxerga o endereço `100.83…` do Tailscale. Por isso o desktop precisa de um endereço público.

1. No desktop, com o Ollama aberto, rode:
   ```
   cloudflared tunnel --url http://localhost:11434 --http-host-header localhost:11434
   ```
2. Copie o link `https://….trycloudflare.com` que aparecer.
3. No site publicado, abra o **painel admin**, escolha **Personalizado** e cole o link. Ele fica salvo no banco e vale para todos.

O link do túnel muda toda vez que o comando é rodado de novo. Quando isso acontecer, cole o novo link no painel admin. Ninguém precisa mexer no Render.

---

## Limites dos planos gratuitos

- **Render:** o servidor dorme depois de 15 minutos sem acesso, e o primeiro acesso seguinte demora cerca de 1 minuto. Antes da aula, abra o site uns 2 minutos antes para acordá-lo. O plano pago (US$ 7/mês) não dorme.
- **Neon:** 0,5 GB de armazenamento, de sobra para uma turma. O banco também pausa quando fica parado, mas volta em menos de 1 segundo.
- **Ollama:** o túnel deixa o Ollama aberto para quem tiver o link, sem senha. O link é aleatório, mas desligue o túnel quando a aula acabar.

## Atualizar depois

Com `git push origin main`, o Render e a Vercel publicam a nova versão sozinhos. O banco no Neon não é alterado.

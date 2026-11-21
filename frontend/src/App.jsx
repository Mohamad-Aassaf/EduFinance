import { useState, useEffect, useRef } from "react";
import { flushSync } from "react-dom";
import Login from "./components/Login";
import Sidebar from "./components/Sidebar";
import Dashboard from "./components/Dashboard";
import Trilha from "./components/Trilha";
import FinBot from "./components/FinBot";
import Simulador from "./components/Simulador";
import Mercado from "./components/Mercado";
import Carteira from "./components/Carteira";
import Noticias from "./components/Noticias";
import Ranking from "./components/Ranking";
import Perfil from "./components/Perfil";
import Historico from "./components/Historico";
import FinBotInspector from "./components/FinBotInspector";
import { SecaoBloqueada, NovoDesbloqueio } from "./components/Desbloqueios";
import TransicaoEntrada from "./components/TransicaoEntrada";
import AdminPanelModal from "./components/AdminPanelModal";
import FinBotExplica from "./components/FinBotExplica";
import { Toaster, AnimatedNumber } from "./components/Feedback";
import { api } from "./api";
import { isMotionEnabled } from "./motion";
import { Flame, Moon, Sun, Menu } from "lucide-react";
import { IconButton } from "./components/ui";

const PALETTE_KEY = "edufinance-palette-v2";

export const PALETTES = [
  {
    id: "original",
    name: "EduFinance Original",
    description: "Índigo clássico + esmeralda",
    primary: "#10b981",
    primaryDark: "#101f3f",
    accent: "#10b981",
    textOnPrimary: "#FFFFFF",
    preview: ["#3b82f6", "#101f3f", "#10B981"],
  },
  {
    id: "blue",
    name: "Azul Corporativo",
    description: "Azul corporativo + laranja",
    primary: "#2563EB",
    primaryDark: "#1E3A8A",
    accent: "#F97316",
    textOnPrimary: "#FFFFFF",
    preview: ["#2563EB", "#1E3A8A", "#F97316"],
  },
  {
    id: "ocean",
    name: "Oceano",
    description: "Azul profundo (#003366 → #007acc)",
    primary: "#007acc",
    primaryDark: "#003366",
    accent: "#66a3ff",
    textOnPrimary: "#FFFFFF",
    preview: ["#007acc", "#003366", "#66a3ff"],
  },
  {
    id: "forest",
    name: "Floresta",
    description: "Verde natureza (#004d00 → #007a33)",
    primary: "#007a33",
    primaryDark: "#004d00",
    accent: "#66b3a1",
    textOnPrimary: "#FFFFFF",
    preview: ["#007a33", "#004d00", "#66b3a1"],
  },
  {
    id: "golden",
    name: "Dourado",
    description: "Amarelo vibrante (#ffcc00 → #ffdb4d)",
    primary: "#ffcc00",
    primaryDark: "#cc9900",
    accent: "#ffdb4d",
    textOnPrimary: "#0F172A",
    preview: ["#ffcc00", "#cc9900", "#ffdb4d"],
  },
  {
    id: "ruby",
    name: "Rubi",
    description: "Vermelho intenso (#990000 → #cc3333)",
    primary: "#cc3333",
    primaryDark: "#990000",
    accent: "#ff6666",
    textOnPrimary: "#FFFFFF",
    preview: ["#cc3333", "#990000", "#ff6666"],
  },
  {
    id: "purple",
    name: "Roxo Real",
    description: "Violeta elegante (#4b0082 → #6a0dad)",
    primary: "#6a0dad",
    primaryDark: "#4b0082",
    accent: "#a64dff",
    textOnPrimary: "#FFFFFF",
    preview: ["#6a0dad", "#4b0082", "#a64dff"],
  },
];

function aplicarPaleta(paleta) {
  const html = document.documentElement;
  html.style.setProperty("--color-primary", paleta.primary);
  html.style.setProperty("--color-primary-dark", paleta.primaryDark);
  html.style.setProperty("--color-accent", paleta.accent);
  html.style.setProperty("--color-text-on-primary", paleta.textOnPrimary);
}

const PAGE_META = {
  dashboard: { title: "Dashboard", subtitle: (user) => `Olá, ${user.nome}! Continue sua jornada de educação financeira.` },
  trilha: { title: "Trilha de Aprendizado", subtitle: () => "Conclua as lições e avance na jornada." },
  finbot: { title: "Professor FinBot", subtitle: () => "Seu assistente de finanças pessoal." },
  simulador: { title: "Simulador", subtitle: () => "Faça projeções de juros compostos e compare diferentes modalidades." },
  mercado: { title: "Mercado", subtitle: () => "Explore ações e invista com seu saldo virtual." },
  carteira: { title: "Minha Carteira", subtitle: () => "Gerencie seus investimentos simulados." },
  noticias: { title: "Notícias", subtitle: () => "Acompanhe o que está acontecendo na economia e no mercado." },
  ranking: { title: "Ranking", subtitle: () => "Acompanhe o progresso dos seus colegas e dispute o topo do ranking." },
  perfil: { title: "Perfil", subtitle: () => "Seus dados, conquistas e personalização." },
  historico: { title: "Histórico", subtitle: () => "Registro de operações de mercado, simulações e conversas com o Professor FinBot." },
};

function HeaderStat({ value, pill, label, context }) {
  return (
    <div className="text-right" data-finbot-context={context}>
      <div className="flex items-center justify-end gap-2">
        <span className="text-2xl lg:text-3xl font-black text-slate-800 leading-none tracking-tight">{value}</span>
        {pill && (
          <span className="text-[10px] font-extrabold px-2 py-1 rounded-full bg-white border border-slate-200 text-slate-600 shadow-sm whitespace-nowrap">
            {pill}
          </span>
        )}
      </div>
      <p className="text-xs font-semibold text-slate-400 mt-1.5">{label}</p>
    </div>
  );
}

export default function App() {
  const [user, setUser] = useState(null);
  const [checkingAuth, setCheckingAuth] = useState(true);
  const [activeTab, setActiveTab] = useState("dashboard");

  const [convite, setConvite] = useState(() => {
    const params = new URLSearchParams(window.location.search);
    const codigo = params.get("convite");
    if (codigo) {
      sessionStorage.setItem("edufinance-convite", codigo);
      window.history.replaceState({}, "", window.location.pathname);
    }
    return codigo || sessionStorage.getItem("edufinance-convite");
  });

  const handleConviteUsado = () => {
    sessionStorage.removeItem("edufinance-convite");
    setConvite(null);
  };

  useEffect(() => {
    if (user && convite) setActiveTab("ranking");
  }, [user, convite]);

  const [sidebarExpanded, setSidebarExpanded] = useState(() => {
    return localStorage.getItem("edufinance-sidebar") === "expanded";
  });
  const [sidebarMobileOpen, setSidebarMobileOpen] = useState(false);

  useEffect(() => {
    localStorage.setItem("edufinance-sidebar", sidebarExpanded ? "expanded" : "collapsed");
  }, [sidebarExpanded]);

  const toggleSidebar = () => {
    if (window.matchMedia("(min-width: 768px)").matches) setSidebarExpanded((v) => !v);
    else setSidebarMobileOpen((v) => !v);
  };

  const [darkMode, setDarkMode] = useState(() => {
    return localStorage.getItem("edufinance-dark") === "true";
  });

  useEffect(() => {
    const html = document.documentElement;
    if (darkMode) html.classList.add("dark");
    else html.classList.remove("dark");
    localStorage.setItem("edufinance-dark", String(darkMode));
  }, [darkMode]);

  // Chave -v2: força todos a passarem uma vez pela paleta padrão nova
  const [paletteId, setPaletteId] = useState(() => {
    return localStorage.getItem(PALETTE_KEY) || "original";
  });

  useEffect(() => {
    const paleta = PALETTES.find((p) => p.id === paletteId) || PALETTES[0];
    aplicarPaleta(paleta);
    localStorage.setItem(PALETTE_KEY, paletteId);
  }, [paletteId]);

  useEffect(() => {
    async function verificarAutenticacao() {
      const token = localStorage.getItem("token");
      if (token) {
        try {
          const perfil = await api.get("/api/perfis/me");
          setUser(perfil);
        } catch (err) {
          console.error("Token inválido ou expirado:", err);
          localStorage.removeItem("token");
          localStorage.removeItem("user");
        }
      }
      setCheckingAuth(false);
    }
    verificarAutenticacao();
  }, []);

  const [desbloqueios, setDesbloqueios] = useState(null);
  const [novosDesbloqueios, setNovosDesbloqueios] = useState([]);
  const liberadosAnteriores = useRef(null);

  useEffect(() => {
    if (!user) {
      setDesbloqueios(null);
      liberadosAnteriores.current = null;
      return;
    }
    api.get("/api/perfis/me/desbloqueios")
      .then((lista) => {
        const liberadosAgora = new Set(lista.filter((d) => d.liberado).map((d) => d.id));
        if (liberadosAnteriores.current) {
          const novos = lista.filter((d) => d.liberado && !liberadosAnteriores.current.has(d.id));
          if (novos.length > 0) setNovosDesbloqueios(novos);
        }
        liberadosAnteriores.current = liberadosAgora;
        setDesbloqueios(lista);
      })
      .catch((err) => console.error("Erro ao carregar desbloqueios:", err));
  }, [user?.id, user?.xp]);

  const recursoBloqueado = (id) => desbloqueios?.find((d) => d.id === id && !d.liberado) || null;
  const bloqueioDaAba = activeTab === "ranking" && convite ? null : recursoBloqueado(activeTab);

  const handleLoginSuccess = (perfil) => {
    setUser(perfil);
    setActiveTab(convite ? "ranking" : "dashboard");
    if (isMotionEnabled()) {
      setTransicao(true);
      setEntradaApp((n) => n + 1);
    }
  };
  const handleLogout = () => { localStorage.removeItem("token"); localStorage.removeItem("user"); setUser(null); };
  const handleUpdateUser = (updatedUser) => setUser(updatedUser);

  const [entradaApp, setEntradaApp] = useState(0);
  const [transicao, setTransicao] = useState(false);
  const [adminAberto, setAdminAberto] = useState(false);

  const toggleDarkMode = (evento) => {
    const novo = !darkMode;
    const html = document.documentElement;
    const aplicar = () => {
      html.classList.toggle("dark", novo);
      flushSync(() => setDarkMode(novo));
    };

    if (!isMotionEnabled()) {
      aplicar();
      return;
    }

    if (!document.startViewTransition) {
      html.classList.add("tema-trocando");
      aplicar();
      setTimeout(() => html.classList.remove("tema-trocando"), 500);
      return;
    }

    const caixa = evento?.currentTarget?.getBoundingClientRect();
    const x = caixa ? caixa.left + caixa.width / 2 : window.innerWidth - 40;
    const y = caixa ? caixa.top + caixa.height / 2 : 40;
    const raio = Math.hypot(Math.max(x, window.innerWidth - x), Math.max(y, window.innerHeight - y));

    html.classList.add("tema-transicao");
    const transicao = document.startViewTransition(aplicar);
    transicao.ready.then(() => {
      html.animate(
        { clipPath: [`circle(0px at ${x}px ${y}px)`, `circle(${raio}px at ${x}px ${y}px)`] },
        { duration: 700, easing: "cubic-bezier(0.65, 0, 0.35, 1)", pseudoElement: "::view-transition-new(root)" }
      );
    });
    transicao.finished.finally(() => html.classList.remove("tema-transicao"));
  };

  if (checkingAuth) {
    return (
      <div className="min-h-screen flex items-center justify-center bg-[#F8FAFC] dark:bg-[#0F172A]">
        <div className="text-sm font-bold text-slate-400 animate-pulse uppercase tracking-wider">
          Carregando plataforma...
        </div>
      </div>
    );
  }

  const page = PAGE_META[activeTab] || PAGE_META.dashboard;

  return (
    <>
      {user ? (
        <div className="flex h-dvh overflow-hidden" style={{ background: "var(--color-bg)" }}>

          <Sidebar
            user={user}
            activeTab={activeTab}
            setActiveTab={setActiveTab}
            onLogout={handleLogout}
            expanded={sidebarExpanded}
            mobileOpen={sidebarMobileOpen}
            onCloseMobile={() => setSidebarMobileOpen(false)}
            bloqueados={new Set((desbloqueios || []).filter((d) => !d.liberado).map((d) => d.id))}
            onAbrirAdmin={() => setAdminAberto(true)}
          />

          <div className="flex-1 flex flex-col min-w-0 overflow-hidden">
            <header className={`shrink-0 w-full max-w-[1440px] mx-auto px-4 md:px-8 pb-4 flex flex-wrap items-start justify-between gap-x-8 gap-y-3 ${activeTab === "finbot" ? "pt-3 md:pt-5 max-md:pb-2" : "pt-5"}`}>
              <div className="flex items-start gap-3 min-w-0">
                <IconButton icon={Menu} label="Abrir ou recolher o menu" onClick={toggleSidebar} className={activeTab === "finbot" ? "md:mt-1" : "mt-1"} />
                <div className="min-w-0">
                  <h1 className={`lg:text-4xl font-extrabold text-slate-800 tracking-tight truncate ${activeTab === "finbot" ? "text-xl md:text-3xl max-md:leading-9" : "text-2xl sm:text-3xl"}`}>
                    {page.title}
                  </h1>
                  <p className={`text-sm text-slate-500 mt-1 ${activeTab === "finbot" ? "hidden md:block" : ""}`}>{page.subtitle(user)}</p>
                </div>
              </div>

              <div className="flex items-start gap-6 lg:gap-10 ml-auto">
                <div className="hidden sm:flex items-start gap-6 lg:gap-10">
                  <HeaderStat
                    value={<AnimatedNumber value={user.xp} />}
                    pill={`Nível ${user.nivel}`}
                    label="XP total"
                    context={`XP (Pontos de Experiência) do usuário: ${user.xp} XP, nível ${user.nivel}. Você ganha XP ao concluir aulas, responder perguntas corretamente e fazer simulações. Acumule 100 XP para subir de nível!`}
                  />
                  <HeaderStat
                    value={
                      <AnimatedNumber
                        value={user.saldoVirtual}
                        format={(v) => `R$ ${v.toLocaleString("pt-BR", { notation: "compact", maximumFractionDigits: 1 })}`}
                      />
                    }
                    label="Saldo virtual"
                    context={`Saldo virtual do usuário: R$ ${user.saldoVirtual.toLocaleString("pt-BR", { minimumFractionDigits: 2 })}. É o dinheiro fictício usado para comprar ações no Mercado e fazer simulações.`}
                  />
                </div>

                <div className="flex items-center gap-2">
                  <div
                    data-finbot-context={`Ofensiva de dias: o usuário está há ${user.ofensivaAtual ?? 0} dia(s) seguidos usando a plataforma EduFinance (recorde: ${user.maiorOfensiva ?? 0}). Cada dia conta no primeiro acesso; pular um dia recomeça a contagem. Manter a ofensiva por 7 e 30 dias desbloqueia conquistas.`}
                    title={`Ofensiva: ${user.ofensivaAtual ?? 0} dia(s) seguidos`}
                    className="flex items-center gap-1.5 px-3 h-9 rounded-full text-sm font-black border shadow-sm select-none cursor-default"
                    style={{
                      background: "color-mix(in srgb, var(--color-accent) 15%, transparent)",
                      color: "var(--color-accent)",
                      borderColor: "color-mix(in srgb, var(--color-accent) 30%, transparent)",
                    }}
                  >
                    <Flame className="w-4 h-4" style={{ fill: "var(--color-accent)", color: "var(--color-accent)" }} />
                    <span>{user.ofensivaAtual ?? 0}</span>
                  </div>
                  <IconButton
                    key={darkMode ? "claro" : "escuro"}
                    className="tema-botao"
                    icon={darkMode ? Sun : Moon}
                    label={darkMode ? "Modo claro" : "Modo escuro"}
                    onClick={toggleDarkMode}
                  />
                </div>
              </div>
            </header>

            <main
              className={`flex-1 min-h-0 ${activeTab === "finbot" ? "overflow-hidden flex flex-col" : "overflow-y-auto"}`}
              style={{ background: "var(--color-bg)" }}
            >
              <div
                key={entradaApp}
                className={`w-full max-w-[1440px] mx-auto ${entradaApp > 0 ? "bv-entrada-app" : ""} ${activeTab === "finbot" ? "flex-1 min-h-0 flex flex-col" : ""}`}
              >
                {!bloqueioDaAba && <FinBotExplica secao={activeTab} user={user} onUpdateUser={handleUpdateUser} />}
                {bloqueioDaAba && <SecaoBloqueada recurso={bloqueioDaAba} onIrParaTrilha={() => setActiveTab("trilha")} />}
                {!bloqueioDaAba && <>
                {activeTab === "dashboard" && <Dashboard user={user} onTabChange={setActiveTab} />}
                {activeTab === "trilha" && <Trilha user={user} onUpdateUser={handleUpdateUser} />}
                {activeTab === "finbot" && (
                  <div className="flex-1 min-h-0 flex flex-col"><FinBot /></div>
                )}
                {activeTab === "simulador" && <Simulador user={user} onUpdateUser={handleUpdateUser} />}
                {activeTab === "mercado" && (
                  <Mercado user={user} onUpdateUser={handleUpdateUser} criptoBloqueada={recursoBloqueado("cripto")} />
                )}
                {activeTab === "carteira" && <Carteira user={user} onUpdateUser={handleUpdateUser} />}
                {activeTab === "noticias" && <Noticias />}
                {activeTab === "ranking" && (
                  <Ranking
                    user={user}
                    onUpdateUser={handleUpdateUser}
                    convite={convite}
                    onConviteUsado={handleConviteUsado}
                  />
                )}
                {activeTab === "perfil" && (
                  <Perfil
                    user={user}
                    onUpdateUser={handleUpdateUser}
                    paletteId={paletteId}
                    onPaletteChange={setPaletteId}
                    palettes={PALETTES}
                  />
                )}
                {activeTab === "historico" && <Historico user={user} />}
                </>}
              </div>
            </main>
          </div>

          {activeTab !== "finbot" && <FinBotInspector />}

          <Toaster />

          <NovoDesbloqueio
            recursos={novosDesbloqueios}
            onFechar={() => setNovosDesbloqueios([])}
            onAbrir={(aba) => { setNovosDesbloqueios([]); setActiveTab(aba); }}
          />

          {transicao && <TransicaoEntrada nome={user.nome} onFim={() => setTransicao(false)} />}

          {user.admin && (
            <AdminPanelModal
              isOpen={adminAberto}
              onClose={() => setAdminAberto(false)}
              user={user}
              onUpdateUser={handleUpdateUser}
              onTrilhaResetada={() => api.get("/api/perfis/me").then(setUser).catch(() => {})}
            />
          )}

        </div>
      ) : (
        <Login onLoginSuccess={handleLoginSuccess} />
      )}
    </>
  );
}

import {
  BookOpen, Calculator, Trophy, User,
  History, MessageSquare, LogOut, LayoutDashboard, LineChart, ShieldCheck, Newspaper, Lock, Settings
} from "lucide-react";
import { Avatar } from "./ui";

// O id precisa bater com as abas do App.jsx
export const MENU_ITEMS = [
  { id: "dashboard", label: "Dashboard", icon: LayoutDashboard },
  { id: "trilha", label: "Trilha de Aprendizado", icon: BookOpen },
  { id: "finbot", label: "Professor FinBot", icon: MessageSquare },
  { id: "simulador", label: "Simulador", icon: Calculator },
  { id: "mercado", label: "Mercado", icon: LineChart },
  { id: "carteira", label: "Carteira", icon: ShieldCheck },
  { id: "noticias", label: "Notícias", icon: Newspaper },
  { id: "ranking", label: "Ranking", icon: Trophy },
  { id: "perfil", label: "Perfil", icon: User },
  { id: "historico", label: "Histórico", icon: History },
];

export default function Sidebar({ user, activeTab, setActiveTab, onLogout, expanded, mobileOpen, onCloseMobile, bloqueados = new Set(), onAbrirAdmin }) {
  const xpProgress = user.xp % 100;

  const showLabels = expanded || mobileOpen;

  const irPara = (id) => {
    setActiveTab(id);
    onCloseMobile();
  };

  return (
    <>
      {mobileOpen && (
        <div className="fixed inset-0 bg-slate-950/50 z-30 md:hidden" onClick={onCloseMobile} />
      )}

      <aside
        className={`
          fixed md:static inset-y-0 left-0 z-40 h-dvh shrink-0
          flex flex-col justify-between overflow-y-auto overflow-x-hidden
          transition-all duration-200
          ${mobileOpen ? "translate-x-0" : "-translate-x-full"} md:translate-x-0
          ${showLabels ? "w-64" : "w-64 md:w-[4.75rem]"}
        `}
        style={{ background: "var(--color-primary-dark)" }}
      >
        <div className={`py-5 space-y-5 ${showLabels ? "px-4" : "px-4 md:px-0"}`}>

          <h1 className={`text-2xl font-extrabold tracking-wide py-1 ${showLabels ? "px-1" : "md:text-center"}`}>
            <span className="text-white">{showLabels ? "Edu" : "E"}</span>
            <span style={{ color: "var(--color-accent)" }}>{showLabels ? "Finance" : "F"}</span>
          </h1>

          <nav className={`flex flex-col gap-2 ${showLabels ? "" : "md:items-center"}`}>
            {MENU_ITEMS.map((item) => {
              const Icon = item.icon;
              const active = activeTab === item.id;
              const bloqueado = bloqueados.has(item.id);

              return (
                <button
                  key={item.id}
                  onClick={() => irPara(item.id)}
                  title={bloqueado ? `${item.label} (bloqueado)` : item.label}
                  aria-current={active ? "page" : undefined}
                  className={`
                    group flex items-center gap-3 rounded-full text-sm font-semibold
                    transition-all duration-150 focus:outline-none
                    ${showLabels ? "w-full pr-4" : "w-full md:w-auto pr-4 md:pr-0"}
                    ${active ? "text-white" : bloqueado ? "text-blue-100/40 hover:text-blue-100/70" : "text-blue-100/70 hover:text-white"}
                  `}
                >
                  <span
                    className={`relative w-11 h-11 rounded-full flex items-center justify-center shrink-0 transition ${
                      active ? "shadow-md" : "bg-white/10 group-hover:bg-white/20"
                    }`}
                    style={active ? { background: "var(--color-primary)", color: "var(--color-text-on-primary)" } : {}}
                  >
                    <Icon className="w-[1.1rem] h-[1.1rem]" />
                    {bloqueado && !showLabels && (
                      <span className="hidden md:flex absolute -bottom-0.5 -right-0.5 w-4 h-4 rounded-full items-center justify-center bg-slate-700 text-white">
                        <Lock className="w-2.5 h-2.5" />
                      </span>
                    )}
                  </span>
                  <span className={`truncate ${showLabels ? "" : "md:hidden"}`}>{item.label}</span>
                  {bloqueado && (
                    <Lock aria-label="bloqueado" className={`w-3.5 h-3.5 shrink-0 ml-auto ${showLabels ? "" : "md:hidden"}`} />
                  )}
                </button>
              );
            })}
          </nav>
        </div>

        <div className={`py-4 border-t border-white/10 flex flex-col gap-3 ${showLabels ? "px-4" : "px-4 md:px-0 md:items-center"}`}>
          <button
            onClick={() => irPara("perfil")}
            title={`${user.nome} — Nível ${user.nivel}, ${user.xp} XP`}
            className={`flex items-center gap-3 text-left focus:outline-none ${showLabels ? "w-full" : "w-full md:w-auto"}`}
            data-finbot-context={`Painel do usuário ${user.nome}. Nível atual: ${user.nivel}. XP total: ${user.xp}. O XP (pontos de experiência) é ganho ao completar aulas e simulações. A cada 100 XP você sobe de nível.`}
          >
            <Avatar nome={user.nome} avatarUrl={user.avatarUrl} className="w-11 h-11 text-lg ring-2 ring-white/20" />
            <div className={`min-w-0 flex-1 ${showLabels ? "" : "md:hidden"}`}>
              <p className="font-bold text-sm text-white truncate">{user.nome}</p>
              <div className="flex items-center gap-1.5 text-xs text-blue-200 mt-0.5">
                <span className="font-semibold">Nível {user.nivel}</span>
                <span>•</span>
                <span style={{ color: "var(--color-accent)" }} className="font-bold">{user.xp} XP</span>
              </div>
              <div className="w-full bg-white/10 h-1.5 rounded-full overflow-hidden mt-1.5">
                <div
                  className="h-full rounded-full transition-all duration-500"
                  style={{ width: `${xpProgress}%`, background: "var(--color-accent)" }}
                />
              </div>
            </div>
          </button>

          {user.admin && (
            <button
              onClick={() => { onAbrirAdmin(); onCloseMobile(); }}
              title="Painel do administrador"
              className={`group flex items-center gap-3 rounded-full text-sm font-semibold text-amber-200/80 hover:text-amber-100 transition focus:outline-none ${
                showLabels ? "w-full" : "w-full md:w-auto"
              }`}
            >
              <span className="w-11 h-11 rounded-full flex items-center justify-center shrink-0 bg-amber-400/15 group-hover:bg-amber-400/25 transition">
                <Settings className="w-[1.1rem] h-[1.1rem]" />
              </span>
              <span className={showLabels ? "" : "md:hidden"}>Administração</span>
            </button>
          )}

          <button
            onClick={onLogout}
            title="Sair"
            className={`group flex items-center gap-3 rounded-full text-sm font-semibold text-blue-100/70 hover:text-red-300 transition focus:outline-none ${
              showLabels ? "w-full" : "w-full md:w-auto"
            }`}
          >
            <span className="w-11 h-11 rounded-full flex items-center justify-center shrink-0 bg-white/10 group-hover:bg-red-900/40 transition">
              <LogOut className="w-[1.1rem] h-[1.1rem]" />
            </span>
            <span className={showLabels ? "" : "md:hidden"}>Sair</span>
          </button>
        </div>
      </aside>
    </>
  );
}

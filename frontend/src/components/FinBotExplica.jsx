import { useEffect, useState } from "react";
import { Bot, CheckCircle2, Circle, RotateCcw, Sparkles, ArrowRight, GraduationCap, X } from "lucide-react";
import { api } from "../api";
import { Button } from "./ui";
import { Confetti } from "./Feedback";

function Negrito({ texto }) {
  return texto.split(/(\*\*[^*]+\*\*)/g).map((parte, i) =>
    parte.startsWith("**") && parte.endsWith("**") ? <strong key={i}>{parte.slice(2, -2)}</strong> : <span key={i}>{parte}</span>
  );
}

function FalaFinBot({ children }) {
  return (
    <div className="flex items-start gap-3">
      <div
        className="w-9 h-9 rounded-full flex items-center justify-center shrink-0 shadow-md"
        style={{ background: "var(--color-primary)", color: "var(--color-text-on-primary)" }}
      >
        <Bot className="w-5 h-5" />
      </div>
      <div className="min-w-0 flex-1 bg-slate-50 border border-slate-100 rounded-sm rounded-tl-none px-4 py-3 text-sm text-slate-700 leading-relaxed space-y-2">
        <p className="text-[10px] font-extrabold uppercase tracking-wider" style={{ color: "var(--color-primary)" }}>
          Professor FinBot
        </p>
        {children}
      </div>
    </div>
  );
}

export function NotaCircular({ nota }) {
  const cor = nota >= 7 ? "#10b981" : nota >= 4 ? "#f59e0b" : "#ef4444";
  const raio = 34;
  const circunferencia = 2 * Math.PI * raio;
  return (
    <div className="relative w-20 h-20 shrink-0">
      <svg viewBox="0 0 80 80" className="w-full h-full -rotate-90">
        <circle cx="40" cy="40" r={raio} fill="none" stroke="currentColor" strokeWidth="7" className="text-slate-100" />
        <circle
          cx="40" cy="40" r={raio} fill="none" stroke={cor} strokeWidth="7" strokeLinecap="round"
          strokeDasharray={circunferencia}
          strokeDashoffset={circunferencia * (1 - nota / 10)}
          style={{ transition: "stroke-dashoffset 900ms ease-out" }}
        />
      </svg>
      <div className="absolute inset-0 flex flex-col items-center justify-center">
        <span className="text-xl font-black text-slate-800 leading-none">{nota}</span>
        <span className="text-[10px] font-bold text-slate-400">de 10</span>
      </div>
    </div>
  );
}

// Pergunta aberta corrigida pela IA contra uma resposta de referência
export function PerguntaAberta({ pergunta, endpoint, placeholder = "Responda com as suas palavras...", onResultado, rotuloContinuar, onContinuar, exigirEntendimento = true }) {
  const [resposta, setResposta] = useState("");
  const [avaliando, setAvaliando] = useState(false);
  const [resultado, setResultado] = useState(null);
  const [erro, setErro] = useState("");

  async function enviar(e) {
    e.preventDefault();
    if (resposta.trim().length < 10) {
      setErro("Escreva pelo menos uma frase com as suas palavras.");
      return;
    }
    setErro("");
    setAvaliando(true);
    try {
      const data = await api.post(endpoint, { resposta: resposta.trim() });
      setResultado(data);
      onResultado?.(data);
    } catch (err) {
      setErro(err.message || "Não consegui avaliar a sua resposta. Tente de novo.");
    } finally {
      setAvaliando(false);
    }
  }

  if (!resultado) {
    return (
      <form onSubmit={enviar} className="space-y-4">
        <FalaFinBot>
          <p className="font-bold text-slate-800">{pergunta}</p>
          <p className="text-xs text-slate-500">Não precisa acertar tudo: eu comparo com uma resposta de referência e te mostro o que faltou.</p>
        </FalaFinBot>
        {avaliando ? (
          <p className="text-xs text-slate-500 font-semibold text-center animate-pulse py-6">
            O FinBot está lendo a sua resposta. Isso pode levar alguns segundos...
          </p>
        ) : (
          <textarea
            value={resposta}
            onChange={(e) => setResposta(e.target.value)}
            rows={4}
            maxLength={1500}
            autoFocus
            placeholder={placeholder}
            className="w-full px-3.5 py-3 border border-slate-200 rounded-sm text-sm text-slate-700 bg-white focus:outline-none focus:ring-2 focus:ring-indigo-500/20 focus:border-indigo-500 resize-none"
          />
        )}
        {erro && <p role="alert" className="text-xs font-bold text-red-600 bg-red-50 border border-red-100 rounded-sm p-2.5">{erro}</p>}
        <div className="flex justify-end">
          <Button type="submit" disabled={avaliando} icon={Sparkles} className="px-5 py-2.5">
            {avaliando ? "Avaliando..." : "Enviar resposta"}
          </Button>
        </div>
      </form>
    );
  }

  const temNota = resultado.nota !== null && resultado.nota !== undefined;
  const entendeu = resultado.entendeu ?? (temNota ? resultado.nota >= 6 : true);
  return (
    <div className="space-y-4 animate-fade-in">
      {temNota && resultado.nota >= 7 && <Confetti />}
      <div className="flex items-center gap-4">
        {temNota && <NotaCircular nota={resultado.nota} />}
        <div className="min-w-0">
          <p className="text-lg font-black text-slate-800">
            {!temNota ? "Obrigado pela resposta!" : resultado.nota >= 9 ? "Mandou muito bem!" : entendeu ? "Você entendeu!" : "Quase lá!"}
          </p>
          <p className="text-xs text-slate-500 font-semibold">
            {resultado.avaliadoPorIa ? "Avaliado pelo Professor FinBot" : "A IA está fora do ar agora"}
            {resultado.xpGanho > 0 && <span className="ml-2 font-black" style={{ color: "var(--color-accent)" }}>+{resultado.xpGanho} XP</span>}
          </p>
        </div>
      </div>

      <FalaFinBot><p>{resultado.feedback}</p></FalaFinBot>

      {resultado.ideias?.length > 0 && (
        <ul className="space-y-1.5">
          {resultado.ideias.map((i) => (
            <li key={i.ideia} className={`flex items-center gap-2 text-xs font-semibold ${i.presente ? "text-emerald-700" : "text-slate-400"}`}>
              {i.presente ? <CheckCircle2 className="w-4 h-4 shrink-0" /> : <Circle className="w-4 h-4 shrink-0" />}
              {i.ideia}
            </li>
          ))}
        </ul>
      )}

      <div className="rounded-sm bg-slate-50 border border-slate-100 p-4 space-y-2">
        <p className="text-[10px] font-extrabold uppercase tracking-wider text-slate-400">Sua resposta</p>
        <p className="text-xs text-slate-600 leading-relaxed italic">"{resposta.trim()}"</p>
        <p className="text-[10px] font-extrabold uppercase tracking-wider text-slate-400 pt-2">Resposta de referência</p>
        <p className="text-xs text-slate-700 leading-relaxed">{resultado.respostaReferencia}</p>
      </div>

      {!entendeu && exigirEntendimento && (
        <p className="text-xs font-semibold text-amber-800 bg-amber-50 border border-amber-100 rounded-sm p-3">
          Para concluir, a nota precisa ser pelo menos {resultado.notaMinima ?? 6}. Releia a explicação e tente de novo!
        </p>
      )}

      <div className="flex flex-col-reverse sm:flex-row items-stretch sm:items-center justify-between gap-2">
        <Button variant="ghost" icon={RotateCcw} onClick={() => { setResultado(null); }}>Responder de novo</Button>
        {onContinuar && (entendeu || !exigirEntendimento) && (
          <Button onClick={() => onContinuar(resultado)} className="px-5 py-2.5">
            {rotuloContinuar || "Continuar"} <ArrowRight className="w-3.5 h-3.5" />
          </Button>
        )}
      </div>
    </div>
  );
}

let cache = { usuario: null, lista: null };

export default function FinBotExplica({ secao, user, onUpdateUser }) {
  const [secoes, setSecoes] = useState(cache.usuario === user.id ? cache.lista : null);
  const [aberto, setAberto] = useState(false);
  const [etapa, setEtapa] = useState("explicacao");

  useEffect(() => {
    if (cache.usuario === user.id && cache.lista) return;
    api.get("/api/compreensao")
      .then((lista) => { cache = { usuario: user.id, lista }; setSecoes(lista); })
      .catch((err) => console.error("Erro ao carregar explicações:", err));
  }, [user.id]);

  const item = secoes?.find((s) => s.secao === secao);
  const chaveVista = `ef-explica-${user.id}-${secao}`;

  useEffect(() => {
    if (!item || item.concluida) return;
    let vista = true;
    try { vista = localStorage.getItem(chaveVista) === "1"; localStorage.setItem(chaveVista, "1"); } catch { vista = true; }
    if (!vista) {
      setEtapa("explicacao");
      setAberto(true);
    }
  }, [item?.secao, item?.concluida]);

  if (!item) return null;

  const abrir = () => { setEtapa("explicacao"); setAberto(true); };

  const registrar = (resultado) => {
    if (!resultado.entendeu) return;
    if (resultado.xpGanho > 0) onUpdateUser(resultado.perfil);
    const lista = secoes.map((s) => (s.secao === secao ? { ...s, concluida: true, nota: resultado.nota } : s));
    cache = { usuario: user.id, lista };
    setSecoes(lista);
  };

  return (
    <>
      <div className="px-4 md:px-8 pt-1 pb-3">
        {item.concluida ? (
          <button
            type="button"
            onClick={abrir}
            className="inline-flex items-center gap-1.5 text-xs font-bold text-slate-500 hover:text-slate-800 bg-white border border-slate-200 rounded-full px-3 py-1.5 transition"
          >
            <GraduationCap className="w-3.5 h-3.5" style={{ color: "var(--color-primary)" }} />
            FinBot explica esta tela
            <CheckCircle2 className="w-3.5 h-3.5 text-emerald-500" />
          </button>
        ) : (
          <div className="flex flex-wrap items-center gap-3 bg-white border border-slate-100 shadow-sm rounded-sm p-3">
            <div
              className="w-9 h-9 rounded-full flex items-center justify-center shrink-0"
              style={{ background: "var(--color-primary)", color: "var(--color-text-on-primary)" }}
            >
              <Bot className="w-5 h-5" />
            </div>
            <div className="min-w-0 flex-1">
              <p className="text-sm font-extrabold text-slate-800">Entenda esta tela com o FinBot</p>
              <p className="text-xs text-slate-500">Uma explicação curta e uma pergunta para ver se ficou claro. Vale +10 XP.</p>
            </div>
            <Button onClick={abrir} className="py-2 px-4">Começar</Button>
          </div>
        )}
      </div>

      {aberto && (
        <div
          className="fixed inset-0 bg-slate-950/50 flex items-end sm:items-center justify-center sm:p-4 z-50 animate-fade-in"
          onMouseDown={(e) => { if (e.target === e.currentTarget) setAberto(false); }}
        >
          <div
            role="dialog"
            aria-modal="true"
            aria-label={`FinBot explica: ${item.titulo}`}
            className="relative bg-white w-full sm:max-w-xl max-h-[92dvh] overflow-y-auto rounded-t-xl sm:rounded-sm shadow-2xl border border-slate-100 p-5 md:p-6 space-y-4"
          >
            <div className="flex items-start justify-between gap-3">
              <div>
                <p className="text-[10px] font-bold uppercase tracking-wider text-indigo-700">FinBot explica</p>
                <h2 className="text-xl font-extrabold text-slate-800">{item.titulo}</h2>
              </div>
              <button type="button" onClick={() => setAberto(false)} aria-label="Fechar"
                className="w-9 h-9 rounded-full flex items-center justify-center text-slate-400 hover:text-slate-700 hover:bg-slate-100">
                <X className="w-4 h-4" />
              </button>
            </div>

            {etapa === "explicacao" ? (
              <div className="space-y-4 animate-fade-in">
                <FalaFinBot>
                  {item.explicacao.map((p, i) => <p key={i}><Negrito texto={p} /></p>)}
                </FalaFinBot>
                <div className="flex justify-between items-center gap-2">
                  <button type="button" onClick={() => setAberto(false)} className="text-xs font-bold text-slate-400 hover:text-slate-600">
                    Agora não
                  </button>
                  <Button onClick={() => setEtapa("pergunta")} className="px-5 py-2.5">
                    Entendi, pode perguntar <ArrowRight className="w-3.5 h-3.5" />
                  </Button>
                </div>
              </div>
            ) : (
              <PerguntaAberta
                pergunta={item.pergunta}
                endpoint={`/api/compreensao/${item.secao}/responder`}
                rotuloContinuar="Concluir"
                onResultado={registrar}
                onContinuar={() => setAberto(false)}
              />
            )}
          </div>
        </div>
      )}
    </>
  );
}

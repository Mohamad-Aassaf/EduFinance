import { useState } from "react";
import { AlertTriangle, CheckCircle2, Info, Lightbulb, Bot, GraduationCap, ShieldCheck } from "lucide-react";
import { api } from "../api";
import { Button } from "./ui";
import { MOTIVOS_VENDA, RISCO, infoAtivo } from "../educacaoInvestidor";

const ESTILO = {
  alerta: { Icone: AlertTriangle, caixa: "bg-red-50 border-red-100", icone: "text-red-500", texto: "text-red-800" },
  atencao: { Icone: Info, caixa: "bg-amber-50 border-amber-100", icone: "text-amber-500", texto: "text-amber-900" },
  dica: { Icone: Lightbulb, caixa: "bg-indigo-50 border-indigo-100", icone: "text-indigo-500", texto: "text-indigo-900" },
  ok: { Icone: CheckCircle2, caixa: "bg-emerald-50 border-emerald-100", icone: "text-emerald-500", texto: "text-emerald-900" },
};

function TextoComNegrito({ texto, className = "" }) {
  return (
    <div className={`space-y-2 ${className}`}>
      {texto.split(/\n{2,}/).map((paragrafo, i) => (
        <p key={i}>
          {paragrafo.split(/(\*\*[^*]+\*\*)/g).map((parte, j) =>
            parte.startsWith("**") && parte.endsWith("**")
              ? <strong key={j}>{parte.slice(2, -2)}</strong>
              : <span key={j}>{parte}</span>
          )}
        </p>
      ))}
    </div>
  );
}

export function FichaAtivo({ codigo }) {
  const info = infoAtivo(codigo);
  return (
    <div className="bg-slate-50 border border-slate-100 rounded-sm p-3 space-y-2">
      <p className="text-[10px] font-bold text-slate-400 uppercase tracking-wider flex items-center gap-1.5">
        <GraduationCap className="w-3.5 h-3.5" /> Conheça o ativo
      </p>
      <div className="flex flex-wrap gap-1.5">
        <span className="text-[10px] font-bold bg-white border border-slate-200 text-slate-600 px-2 py-0.5 rounded-full">{info.classe}</span>
        <span className="text-[10px] font-bold bg-white border border-slate-200 text-slate-600 px-2 py-0.5 rounded-full">{info.setor}</span>
        <span className="text-[10px] font-bold bg-white border border-slate-200 text-slate-600 px-2 py-0.5 rounded-full inline-flex items-center gap-1">
          Risco
          {[1, 2, 3, 4, 5].map((n) => (
            <span key={n} className={`w-1.5 h-1.5 rounded-full ${n <= info.risco ? "bg-orange-500" : "bg-slate-200"}`} />
          ))}
          <span className="sr-only">{RISCO[info.risco]}</span>
        </span>
      </div>
      <p className="text-xs text-slate-600 leading-relaxed">{info.sobre}</p>
    </div>
  );
}

export function ListaAvisos({ avisos }) {
  if (!avisos?.length) return null;
  return (
    <ul className="space-y-1.5">
      {avisos.map((a, i) => {
        const { Icone, caixa, icone, texto } = ESTILO[a.tipo] || ESTILO.dica;
        return (
          <li key={i} className={`flex gap-2 p-2.5 rounded-sm border text-xs leading-relaxed ${caixa}`}>
            <Icone className={`w-4 h-4 shrink-0 mt-0.5 ${icone}`} />
            <span className={texto}>{a.texto}</span>
          </li>
        );
      })}
    </ul>
  );
}

export function SaudeCarteira({ diagnostico }) {
  if (!diagnostico) return null;
  const cor = diagnostico.nota >= 80 ? "#10b981" : diagnostico.nota >= 55 ? "#f59e0b" : "#ef4444";
  return (
    <div className="bg-white p-4 md:p-6 rounded-sm shadow-sm border border-slate-100 space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-3 border-b border-slate-100 pb-3">
        <h3 className="text-sm font-bold text-slate-800 flex items-center gap-2">
          <ShieldCheck className="w-4 h-4 text-slate-400" />
          Saúde da carteira
        </h3>
        <div className="flex items-center gap-3">
          <div className="w-28 h-2 bg-slate-100 rounded-full overflow-hidden" aria-hidden="true">
            <div className="h-full rounded-full transition-all duration-500" style={{ width: `${diagnostico.nota}%`, background: cor }} />
          </div>
          <span className="text-xs font-black" style={{ color: cor }}>
            {diagnostico.nota}/100 · {diagnostico.nivel}
          </span>
        </div>
      </div>
      <p className="text-xs text-slate-500">
        {diagnostico.ativos} {diagnostico.ativos === 1 ? "ativo" : "ativos"} em {diagnostico.setores}{" "}
        {diagnostico.setores === 1 ? "setor" : "setores"}. A nota mede diversificação e risco, não lucro.
      </p>
      <ul className="grid grid-cols-1 md:grid-cols-2 gap-2">
        {diagnostico.pontos.map((p, i) => {
          const { Icone, caixa, icone, texto } = ESTILO[p.tipo] || ESTILO.dica;
          return (
            <li key={i} className={`flex gap-2.5 p-3 rounded-sm border ${caixa}`}>
              <Icone className={`w-4 h-4 shrink-0 mt-0.5 ${icone}`} />
              <div className={`text-xs leading-relaxed ${texto}`}>
                <p className="font-bold">{p.titulo}</p>
                <p>{p.texto}</p>
              </div>
            </li>
          );
        })}
      </ul>
    </div>
  );
}

export function ReflexaoVenda({ venda, onConfirmar, onCancelar, enviando = false }) {
  const [motivo, setMotivo] = useState(null);
  const [comentario, setComentario] = useState("");
  const [carregando, setCarregando] = useState(false);
  const [retorno, setRetorno] = useState(null);
  const [erro, setErro] = useState("");

  const pedirAjuda = async () => {
    setCarregando(true);
    setErro("");
    try {
      setRetorno(await api.post("/api/finbot/reflexao-venda", { ...venda, motivo, comentario }));
    } catch (err) {
      setErro(err.message || "Não foi possível falar com o FinBot agora.");
    } finally {
      setCarregando(false);
    }
  };

  if (!retorno) {
    return (
      <div className="space-y-4">
        <div className="flex gap-3 items-start">
          <div className="w-9 h-9 rounded-sm bg-indigo-50 text-indigo-500 flex items-center justify-center border border-indigo-100 shrink-0">
            <Bot className="w-4 h-4" />
          </div>
          <p className="text-sm text-slate-700 leading-relaxed">
            Antes de vender <strong>{venda.quantidade} {venda.ativo}</strong>, me conta: <strong>por que você quer vender?</strong>
          </p>
        </div>
        <div className="flex flex-wrap gap-1.5" role="radiogroup" aria-label="Motivo da venda">
          {MOTIVOS_VENDA.map((m) => (
            <button
              key={m.id}
              type="button"
              role="radio"
              aria-checked={motivo === m.id}
              onClick={() => setMotivo(m.id)}
              className={`text-xs font-bold px-3 py-1.5 rounded-full border transition ${motivo === m.id
                ? "bg-indigo-600 border-indigo-600 text-white"
                : "bg-white border-slate-200 text-slate-600 hover:border-indigo-300"}`}
            >
              {m.label}
            </button>
          ))}
        </div>
        <textarea
          value={comentario}
          onChange={(e) => setComentario(e.target.value.slice(0, 300))}
          rows={2}
          placeholder="Quer explicar melhor? (opcional)"
          className="w-full px-3 py-2 border border-slate-200 rounded-sm text-sm focus:outline-none focus:ring-2 focus:ring-indigo-500/20 focus:border-indigo-500"
        />
        {erro && <p className="text-xs font-bold text-red-700 bg-red-50 border border-red-100 p-2.5 rounded-sm">{erro}</p>}
        <div className="flex flex-col gap-2">
          <Button onClick={pedirAjuda} disabled={!motivo || carregando} icon={Bot} className="w-full py-2.5">
            {carregando ? "O FinBot está pensando..." : "Conversar com o FinBot"}
          </Button>
          <div className="flex justify-between">
            <button type="button" onClick={onCancelar} className="text-xs font-bold text-slate-500 hover:text-slate-700">
              Voltar
            </button>
            <button type="button" onClick={onConfirmar} disabled={enviando} className="text-xs font-semibold text-slate-400 hover:text-slate-600">
              Vender sem refletir
            </button>
          </div>
        </div>
      </div>
    );
  }

  return (
    <div className="space-y-4">
      <p className="text-xs text-slate-500 bg-slate-50 border border-slate-100 rounded-sm p-3 leading-relaxed">{retorno.resumo}</p>
      <div className="flex gap-3 items-start">
        <div className="w-9 h-9 rounded-sm bg-indigo-50 text-indigo-500 flex items-center justify-center border border-indigo-100 shrink-0">
          <Bot className="w-4 h-4" />
        </div>
        <div className="min-w-0 space-y-2">
          <span className="text-[10px] font-bold uppercase tracking-wider text-indigo-700 bg-indigo-50 px-2 py-0.5 rounded-full">
            {retorno.conceito}
          </span>
          <TextoComNegrito texto={retorno.resposta} className="text-sm text-slate-700 leading-relaxed" />
          {retorno.fonte === "padrao" && (
            <p className="text-[10px] text-slate-400 italic">O FinBot está offline; esta é uma explicação padrão da plataforma.</p>
          )}
        </div>
      </div>
      {retorno.dicaImposto && <ListaAvisos avisos={[{ tipo: "dica", texto: retorno.dicaImposto }]} />}
      <p className="text-[10px] text-slate-400">O FinBot não decide por você: a escolha é sua.</p>
      <div className="flex gap-2">
        <Button variant="secondary" className="w-1/2" onClick={onCancelar}>Manter minhas ações</Button>
        <Button variant="danger" className="w-1/2" onClick={onConfirmar} disabled={enviando}>
          {enviando ? "Vendendo..." : "Confirmar venda"}
        </Button>
      </div>
    </div>
  );
}

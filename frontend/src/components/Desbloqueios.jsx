import { Lock, LockOpen, BookOpen } from "lucide-react";
import { Button, Modal } from "./ui";
import { Confetti } from "./Feedback";

export function SecaoBloqueada({ recurso, onIrParaTrilha }) {
  const faltam = recurso?.aulasFaltando ?? 0;
  return (
    <div className="px-4 md:px-8 pt-6 pb-8 flex justify-center animate-fade-in">
      <div className="bg-white border border-slate-100 shadow-sm rounded-sm max-w-md w-full p-8 text-center space-y-4">
        <div className="w-16 h-16 mx-auto rounded-full bg-slate-100 text-slate-400 flex items-center justify-center">
          <Lock className="w-7 h-7" />
        </div>
        <div className="space-y-1">
          <h2 className="text-lg font-extrabold text-slate-800">{recurso?.nome} ainda está bloqueado</h2>
          <p className="text-sm text-slate-500 leading-relaxed">
            No EduFinance você aprende o conceito antes de usar a ferramenta.
          </p>
        </div>
        {recurso?.licaoTitulo && (
          <div className="bg-indigo-50 border border-indigo-100 rounded-sm p-4 text-left space-y-1">
            <p className="text-[10px] font-bold uppercase tracking-wider text-indigo-700">Para liberar</p>
            <p className="text-sm font-bold text-indigo-900">Conclua a aula “{recurso.licaoTitulo}”</p>
            <p className="text-xs text-indigo-700">
              {faltam <= 1 ? "É a sua próxima aula na trilha." : `Faltam ${faltam} aulas na trilha até ela.`}
            </p>
          </div>
        )}
        <Button icon={BookOpen} onClick={onIrParaTrilha} className="w-full py-2.5">Ir para a trilha</Button>
      </div>
    </div>
  );
}

export function NovoDesbloqueio({ recursos, onAbrir, onFechar }) {
  if (!recursos?.length) return null;
  const principal = recursos.find((r) => r.id !== "historico" && r.id !== "carteira") || recursos[0];
  return (
    <Modal title="Nova seção liberada!" onClose={onFechar}>
      <Confetti />
      <div className="flex gap-3 items-start">
        <div className="w-11 h-11 rounded-full flex items-center justify-center shrink-0 bg-emerald-50 text-emerald-600">
          <LockOpen className="w-5 h-5" />
        </div>
        <div className="space-y-2 min-w-0">
          {recursos.map((r) => (
            <div key={r.id}>
              <p className="text-sm font-extrabold text-slate-800">{r.nome}</p>
              <p className="text-xs text-slate-500 leading-relaxed">{r.descricao}</p>
            </div>
          ))}
        </div>
      </div>
      <div className="flex gap-2">
        <Button variant="secondary" className="w-1/2" onClick={onFechar}>Depois</Button>
        <Button className="w-1/2" onClick={() => onAbrir(principal.id === "cripto" ? "mercado" : principal.id)}>
          Abrir {principal.id === "cripto" ? "Mercado" : principal.nome}
        </Button>
      </div>
    </Modal>
  );
}

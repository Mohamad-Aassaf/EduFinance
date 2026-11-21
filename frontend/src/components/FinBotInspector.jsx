import { useState, useEffect, useRef } from "react";
import { Bot, X, Loader2, Zap, Eye } from "lucide-react";
import { api } from "../api";
import { isMotionEnabled } from "../motion";

const RAIO_LUZ = 110;

function Holofote({ buttonRef, iconRef }) {
  const sombraRef = useRef(null);
  const feixeRef = useRef(null);
  const gradienteRef = useRef(null);
  const brilhoRef = useRef(null);

  useEffect(() => {
    const alvo = { x: window.innerWidth / 2, y: window.innerHeight / 2 };
    const atual = { ...alvo };
    let quadro;

    const aoMover = (e) => {
      alvo.x = e.clientX;
      alvo.y = e.clientY;
    };

    const desenhar = () => {
      const suave = isMotionEnabled() ? 0.18 : 1;
      atual.x += (alvo.x - atual.x) * suave;
      atual.y += (alvo.y - atual.y) * suave;
      const { x, y } = atual;

      sombraRef.current?.style.setProperty("--luz-x", `${x}px`);
      sombraRef.current?.style.setProperty("--luz-y", `${y}px`);

      const botao = buttonRef.current?.getBoundingClientRect();
      if (botao && feixeRef.current) {
        const bx = botao.left + botao.width / 2;
        const by = botao.top + botao.height / 2;
        const dx = x - bx;
        const dy = y - by;
        const dist = Math.hypot(dx, dy) || 1;
        const px = -dy / dist;
        const py = dx / dist;
        const base = 10;
        const boca = RAIO_LUZ * 0.85;
        feixeRef.current.setAttribute(
          "points",
          [
            `${bx + px * base},${by + py * base}`,
            `${x + px * boca},${y + py * boca}`,
            `${x - px * boca},${y - py * boca}`,
            `${bx - px * base},${by - py * base}`,
          ].join(" ")
        );
        gradienteRef.current?.setAttribute("x1", bx);
        gradienteRef.current?.setAttribute("y1", by);
        gradienteRef.current?.setAttribute("x2", x);
        gradienteRef.current?.setAttribute("y2", y);
        brilhoRef.current?.setAttribute("cx", x);
        brilhoRef.current?.setAttribute("cy", y);

        const angulo = Math.max(-30, Math.min(30, (Math.atan2(dy, dx) * 180) / Math.PI + 135));
        iconRef.current?.style.setProperty("--olhar", `${angulo}deg`);
      }

      quadro = requestAnimationFrame(desenhar);
    };

    window.addEventListener("pointermove", aoMover, { passive: true });
    quadro = requestAnimationFrame(desenhar);
    return () => {
      window.removeEventListener("pointermove", aoMover);
      cancelAnimationFrame(quadro);
    };
  }, [buttonRef, iconRef]);

  return (
    <div data-finbot-ignore="true" aria-hidden="true" className="fixed inset-0 z-[9990] pointer-events-none holofote-entrada">
      <div ref={sombraRef} className="absolute inset-0 holofote-sombra" style={{ "--luz-raio": `${RAIO_LUZ}px` }} />
      <svg className="absolute inset-0 w-full h-full">
        <defs>
          <linearGradient id="holofote-feixe" ref={gradienteRef} gradientUnits="userSpaceOnUse">
            <stop offset="0%" stopColor="#fff7d6" stopOpacity="0.55" />
            <stop offset="100%" stopColor="#fff7d6" stopOpacity="0.08" />
          </linearGradient>
          <radialGradient id="holofote-brilho">
            <stop offset="0%" stopColor="#fffbeb" stopOpacity="0.28" />
            <stop offset="70%" stopColor="#fffbeb" stopOpacity="0.1" />
            <stop offset="100%" stopColor="#fffbeb" stopOpacity="0" />
          </radialGradient>
        </defs>
        <polygon ref={feixeRef} fill="url(#holofote-feixe)" className="holofote-feixe" />
        <circle ref={brilhoRef} r={RAIO_LUZ} fill="url(#holofote-brilho)" />
      </svg>
    </div>
  );
}

export default function FinBotInspector() {

  const [isInspecting, setIsInspecting] = useState(false);

  const [showPanel, setShowPanel] = useState(false);

  const [loading, setLoading] = useState(false);

  const [result, setResult] = useState("");

  const [targetInfo, setTargetInfo] = useState("");

  // Painel e botão não podem ser inspecionados
  const panelRef = useRef(null);

  const buttonRef = useRef(null);

  const iconRef = useRef(null);

  function extrairContexto(elemento) {
    const elementoComContexto = elemento.closest("[data-finbot-context]");
    if (elementoComContexto) {
      return elementoComContexto.dataset.finbotContext;
    }

    const card = elemento.closest(
      "article, section, [class*='rounded'], [class*='card'], li, tr"
    );

    const texto = (card || elemento).textContent?.trim() ?? "";

    if (texto.length > 5) {
      return `Elemento da interface EduFinance com o conteúdo: "${texto.slice(0, 200)}"`;
    }

    return "Um elemento da interface da plataforma EduFinance.";
  }

  async function perguntarFinBot(contexto) {
    setLoading(true);
    setResult("");
    setShowPanel(true);

    const prompt =
      `O usuário da plataforma EduFinance está aprendendo sobre finanças e clicou para entender o seguinte elemento: ${contexto}. ` +
      `Por favor, explique de forma didática, clara e em português do Brasil o que é isso, ` +
      `como funciona e qual a sua importância no contexto de educação financeira e investimentos. ` +
      `Seja conciso (no máximo 3 parágrafos curtos).`;

    try {
      const resposta = await api.post("/api/finbot/chat", {
        model: "llama3.2:1b",
        message: prompt,
      });
      setResult(resposta.reply);
    } catch (err) {
      setResult(
        "❌ Não consegui explicar agora. Verifique se o Ollama está rodando (`ollama serve`)."
      );
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => {
    if (!isInspecting) return;

    document.body.classList.add("finbot-inspecting");

    let elementoDestacado = null;

    function aoPassarMouse(evento) {
      if (
        panelRef.current?.contains(evento.target) ||
        buttonRef.current?.contains(evento.target)
      ) {
        return;
      }

      if (elementoDestacado) {
        elementoDestacado.classList.remove("finbot-inspect-target");
      }

      elementoDestacado = evento.target;
      elementoDestacado.classList.add("finbot-inspect-target");
    }

    function aoSairMouse(evento) {
      if (elementoDestacado) {
        elementoDestacado.classList.remove("finbot-inspect-target");
        elementoDestacado = null;
      }
    }

    function aoClicar(evento) {
      if (
        panelRef.current?.contains(evento.target) ||
        buttonRef.current?.contains(evento.target)
      ) {
        return;
      }

      evento.preventDefault();
      evento.stopPropagation();

      const contexto = extrairContexto(evento.target);
      setTargetInfo(contexto.slice(0, 80) + (contexto.length > 80 ? "..." : ""));

      setIsInspecting(false);

      if (elementoDestacado) {
        elementoDestacado.classList.remove("finbot-inspect-target");
        elementoDestacado = null;
      }

      perguntarFinBot(contexto);
    }

    function aoApertarTecla(evento) {
      if (evento.key === "Escape") {
        setIsInspecting(false);
        document
          .querySelectorAll(".finbot-inspect-target")
          .forEach((el) => el.classList.remove("finbot-inspect-target"));
      }
    }

    document.addEventListener("mouseover", aoPassarMouse, true);
    document.addEventListener("mouseout", aoSairMouse, true);
    document.addEventListener("click", aoClicar, true);
    document.addEventListener("keydown", aoApertarTecla);

    return () => {
      document.body.classList.remove("finbot-inspecting");
      document.removeEventListener("mouseover", aoPassarMouse, true);
      document.removeEventListener("mouseout", aoSairMouse, true);
      document.removeEventListener("click", aoClicar, true);
      document.removeEventListener("keydown", aoApertarTecla);
      document
        .querySelectorAll(".finbot-inspect-target")
        .forEach((el) => el.classList.remove("finbot-inspect-target"));
    };
  }, [isInspecting]);

  return (
    <>
      {isInspecting && <Holofote buttonRef={buttonRef} iconRef={iconRef} />}

      {isInspecting && (
        <div
          data-finbot-ignore="true"
          aria-hidden="true"
          className="fixed bottom-[5.25rem] right-6 z-[9998] pointer-events-none holofote-balao
                     bg-white text-slate-700 text-xs font-bold px-3.5 py-2 rounded-xl shadow-xl
                     flex items-center gap-2"
        >
          Estou esperando… escolha algo!
          <span className="holofote-pontinhos">
            <span /><span /><span />
          </span>
        </div>
      )}

      {isInspecting && (
        <div
          className="fixed top-4 left-1/2 -translate-x-1/2 z-[9999]
                     bg-[#1E3A8A] text-white px-5 py-3 rounded-sm shadow-2xl
                     flex items-center gap-3 text-sm font-semibold
                     animate-slide-up"
          data-finbot-ignore="true"
        >
          <Eye className="w-4 h-4 text-[#F97316]" />
          <span>Clique em qualquer elemento para o FinBot explicar!</span>
          <span className="text-xs text-blue-200 ml-1">(ESC para cancelar)</span>
        </div>
      )}

      <button
        ref={buttonRef}
        data-finbot-ignore="true"
        onClick={() => {
          if (isInspecting) {
            setIsInspecting(false);
          } else {
            setIsInspecting(true);
            setShowPanel(false);
          }
        }}
        title={isInspecting ? "Cancelar inspeção (ESC)" : "Pergunte ao FinBot sobre qualquer elemento"}
        aria-label={isInspecting ? "Cancelar inspeção" : "Pergunte ao FinBot sobre qualquer elemento"}
        className={`
          fixed bottom-6 right-6 ${isInspecting ? "z-[9998]" : "z-40"}
          w-14 h-14 rounded-full shadow-2xl
          flex items-center justify-center
          transition-all duration-200 active:scale-95
          ${isInspecting ? "holofote-botao" : ""}
        `}
        style={{
          background: isInspecting ? "var(--color-accent)" : "var(--color-primary)",
        }}
      >
        <span ref={iconRef} className={isInspecting ? "holofote-rosto" : "inline-flex"}>
          <Bot className="w-6 h-6 text-white" />
        </span>
        {isInspecting && (
          <span className="absolute -top-1 -right-1 w-5 h-5 rounded-full bg-white text-slate-600 shadow flex items-center justify-center">
            <X className="w-3 h-3" />
          </span>
        )}
      </button>

      {showPanel && (
        <div
          ref={panelRef}
          data-finbot-ignore="true"
          className="fixed bottom-24 right-6 z-[9997] w-96 max-w-[calc(100vw-2rem)]
                     bg-white dark:bg-[#1E2942] rounded-sm shadow-2xl
                     border border-slate-100 dark:border-slate-700/30
                     animate-slide-up overflow-hidden"
        >
          <div
            className="flex items-center justify-between px-4 py-3 border-b border-slate-100 dark:border-slate-700/30"
            style={{ background: "var(--color-primary)" }}
          >
            <div className="flex items-center gap-2">
              <Bot className="w-4 h-4 text-white" />
              <span className="text-sm font-bold text-white">Professor FinBot</span>
            </div>
            <button
              onClick={() => setShowPanel(false)}
              className="text-blue-200 hover:text-white transition"
            >
              <X className="w-4 h-4" />
            </button>
          </div>

          {targetInfo && (
            <div className="px-4 py-2 bg-blue-50 dark:bg-blue-900/20 border-b border-blue-100 dark:border-blue-900/30">
              <p className="text-[11px] text-blue-700 dark:text-blue-300 font-medium leading-snug">
                🔍 <span className="opacity-70">Explicando:</span> {targetInfo}
              </p>
            </div>
          )}

          <div className="px-4 py-4 max-h-72 overflow-y-auto">
            {loading ? (
              <div className="flex flex-col items-center gap-3 py-6 text-center">
                <Loader2 className="w-6 h-6 text-[#2563EB] animate-spin" />
                <p className="text-xs text-slate-500 dark:text-slate-400">
                  FinBot está analisando...
                </p>
              </div>
            ) : result ? (
              <div
                className="bot-message text-sm leading-relaxed text-slate-700 dark:text-slate-200"
                dangerouslySetInnerHTML={{
                  __html: result
                    .replace(/\*\*(.+?)\*\*/g, "<strong>$1</strong>")
                    .replace(/\*(.+?)\*/g, "<em>$1</em>")
                    .replace(/^[-•] (.+)$/gm, "<li>$1</li>")
                    .replace(/(<li>[\s\S]*?<\/li>)/g, "<ul>$1</ul>")
                    .replace(/\n\n/g, "<br/><br/>")
                    .replace(/\n/g, "<br/>"),
                }}
              />
            ) : null}
          </div>

          {!loading && result && (
            <div className="px-4 py-2 border-t border-slate-100 dark:border-slate-700/30 flex items-center gap-2">
              <Zap className="w-3.5 h-3.5 text-[#F97316]" />
              <span className="text-[10px] text-slate-400 dark:text-slate-500">
                Powered by Ollama · llama3.2:1b
              </span>
            </div>
          )}
        </div>
      )}
    </>
  );
}

import { useEffect, useRef } from "react";
import FundoMarca from "./FundoMarca";

// Cortina com a marca que sobe logo após o login, revelando a plataforma
export default function TransicaoEntrada({ nome, onFim }) {
  const fim = useRef(onFim);
  fim.current = onFim;
  useEffect(() => {
    const t = setTimeout(() => fim.current(), 1600);
    return () => clearTimeout(t);
  }, []);

  const primeiroNome = (nome || "").split(" ")[0];

  return (
    <div
      aria-hidden="true"
      className="fixed inset-0 z-[60] bv-persiana pointer-events-none flex items-center justify-center"
      style={{ background: "var(--color-primary-dark)" }}
    >
      <FundoMarca idGradiente="transicao-entrada" />
      <div className="relative text-center text-white bv-conteudo-saida" style={{ animationDelay: "300ms" }}>
        <p className="text-4xl md:text-5xl font-extrabold tracking-tight">
          Edu<span style={{ color: "var(--color-accent)" }}>Finance</span>
        </p>
        {primeiroNome && <p className="text-sm text-blue-100/80 font-semibold mt-2">Olá, {primeiroNome}!</p>}
      </div>
      <div
        className="absolute left-0 right-0 bottom-0 h-[3px]"
        style={{
          background: "linear-gradient(90deg, transparent, var(--color-accent), transparent)",
          boxShadow: "0 0 28px 4px var(--color-accent)",
        }}
      />
    </div>
  );
}

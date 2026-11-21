import { useState, useEffect } from "react";
import { Search, DollarSign, TrendingUp, TrendingDown, Lock } from "lucide-react";
import { api } from "../api";
import ReactApexChart from "react-apexcharts";
import { useDarkMode, chartTheme } from "../theme";
import { toast } from "../motion";
import { FichaAtivo, ListaAvisos, ReflexaoVenda } from "./EducacaoInvestidor";
import { analisarCompra, calcularPosicoes, ehCripto, fmtPreco, fmtQtd } from "../educacaoInvestidor";

const CLASSES = [
  { id: "todos", label: "Todos" },
  { id: "acao", label: "Ações" },
  { id: "fii", label: "Fundos imobiliários" },
  { id: "cripto", label: "Criptomoedas" },
];

const qtdInicial = (ativo) => (ehCripto(ativo.classe) ? Math.max(0.000001, Math.round((100 / ativo.regularMarketPrice) * 1e6) / 1e6) : 1);

export default function Mercado({ user, onUpdateUser, criptoBloqueada = null }) {
  const [stocks, setStocks] = useState([]);
  const [legado, setLegado] = useState({});
  const [classe, setClasse] = useState("todos");
  const [carregandoCotacoes, setCarregandoCotacoes] = useState(true);
  const [search, setSearch] = useState("");
  const [transactions, setTransactions] = useState([]);
  const [selectedStock, setSelectedStock] = useState(null);
  const [qty, setQty] = useState(1);
  const [tradeTab, setTradeTab] = useState("buy");
  const [error, setError] = useState("");
  const [successMsg, setSuccessMsg] = useState("");
  const [refletindo, setRefletindo] = useState(false);
  const [enviando, setEnviando] = useState(false);
  const tema = chartTheme(useDarkMode());

  async function loadTransactions() {
    try {
      const data = await api.get(`/api/portfolio/transacoes/usuario/${user.id}`);
      setTransactions(data);
    } catch (err) {
      console.error("Erro ao carregar transações:", err);
    }
  }

  async function loadCotacoes() {
    try {
      const data = await api.get("/api/mercado/cotacoes");
      setStocks(data.ativos || []);
      setLegado(data.legado || {});
    } catch (err) {
      console.error("Erro ao carregar cotações:", err);
    } finally {
      setCarregandoCotacoes(false);
    }
  }

  useEffect(() => {
    loadTransactions();
    loadCotacoes();
    const interval = setInterval(loadCotacoes, 60000);
    return () => clearInterval(interval);
  }, [user.id]);

  const posicoes = calcularPosicoes(transactions);
  const holdings = new Map([...posicoes].map(([codigo, p]) => [codigo, p.quantity]));
  const precoDe = (codigo, reserva) => stocks.find((s) => s.symbol === codigo)?.regularMarketPrice ?? legado[codigo] ?? reserva;

  const filtered = stocks.filter(
    (s) =>
      (classe === "todos" || s.classe === classe) &&
      (s.symbol.toLowerCase().includes(search.toLowerCase()) ||
        s.shortName.toLowerCase().includes(search.toLowerCase()))
  );

  const handleStockClick = (stock) => {
    setSelectedStock(stock);
    setQty(qtdInicial(stock));
    setTradeTab("buy");
    setError("");
    setSuccessMsg("");
    setRefletindo(false);
  };

  const handleTradeSubmit = async (e) => {
    e.preventDefault();
    if (!selectedStock) return;
    setError("");
    setSuccessMsg("");

    const total = qty * selectedStock.regularMarketPrice;

    if (tradeTab === "buy" && total > user.saldoVirtual) {
      setError("Saldo virtual insuficiente.");
      return;
    }

    const ownedQty = holdings.get(selectedStock.symbol) || 0;
    if (tradeTab === "sell" && qty > ownedQty) {
      setError("Quantidade insuficiente de ações para vender.");
      return;
    }

    if (tradeTab === "sell" && !refletindo) {
      setRefletindo(true);
      return;
    }
    await executarOperacao();
  };

  const executarOperacao = async () => {
    setEnviando(true);
    try {
      const response = await api.post("/api/portfolio/transacoes", {
        usuarioId: user.id,
        stockCode: selectedStock.symbol,
        transactionType: tradeTab,
        quantity: qty,
      });

      onUpdateUser(response.perfil);
      setSuccessMsg(`Operação de ${tradeTab === "buy" ? "compra" : "venda"} realizada com sucesso!`);
      toast(`${tradeTab === "buy" ? "Compra" : "Venda"} de ${fmtQtd(qty)} ${selectedStock.symbol} a ${fmtPreco(response.transacao.pricePerUnit)} realizada.`);
      loadTransactions();
      setTimeout(() => setSelectedStock(null), 1500);
      setRefletindo(false);
    } catch (err) {
      setError(err.message || "Erro ao processar transação.");
      setRefletindo(false);
    } finally {
      setEnviando(false);
    }
  };

  const currentOwned = selectedStock ? holdings.get(selectedStock.symbol) || 0 : 0;
  const totalCost = selectedStock ? qty * selectedStock.regularMarketPrice : 0;

  const buildSparklineOptions = (stock) => {
    const historico = stock.historico?.length > 1 ? stock.historico : [];
    const subiu = historico.length > 1 ? historico[historico.length - 1] >= historico[0] : stock.regularMarketChangePercent >= 0;
    const cor = subiu ? "#10b981" : "#ef4444";
    const minimo = historico.length ? Math.min(...historico) : 0;
    const maximo = historico.length ? Math.max(...historico) : 0;
    const variacaoPeriodo = historico.length > 1 ? ((historico[historico.length - 1] / historico[0]) - 1) * 100 : 0;

    const series = [{ name: "Preço", data: historico }];
    const options = {
      chart: {
        type: "area",
        height: 150,
        toolbar: { show: false },
        zoom: { enabled: false },
        animations: { enabled: true, speed: 400 },
        background: "transparent",
        parentHeightOffset: 0,
      },
      stroke: { curve: "smooth", width: 2.5, colors: [cor] },
      colors: [cor],
      fill: { type: "gradient", gradient: { shadeIntensity: 1, opacityFrom: 0.35, opacityTo: 0.02, stops: [0, 100] } },
      dataLabels: { enabled: false },
      grid: { borderColor: tema.grid || "#e2e8f0", strokeDashArray: 3, padding: { left: 4, right: 8, top: 0, bottom: 0 } },
      xaxis: { labels: { show: false }, axisBorder: { show: false }, axisTicks: { show: false }, tooltip: { enabled: false } },
      yaxis: {
        tickAmount: 3,
        labels: {
          style: { fontSize: "10px", colors: tema.text },
          formatter: (v) => v.toLocaleString("pt-BR", { maximumFractionDigits: v >= 1000 ? 0 : 2 }),
        },
      },
      tooltip: {
        theme: tema.mode,
        x: { show: false },
        y: { formatter: (v) => fmtPreco(v), title: { formatter: () => "" } },
        marker: { show: false },
      },
      theme: { mode: tema.mode },
    };

    return { series, options, minimo, maximo, variacaoPeriodo, temHistorico: historico.length > 1 };
  };

  return (
    <div className="px-4 md:px-8 pt-2 pb-8 space-y-6 animate-[fadeIn_0.3s_ease-out]">
      <div className="flex flex-col-reverse md:flex-row md:items-stretch gap-3">
      <div className="relative flex-1">
        <Search className="absolute left-4 top-1/2 -translate-y-1/2 w-4 h-4 text-slate-400" />
        <input
          type="text"
          placeholder="Buscar ativo por código ou nome..."
          value={search}
          onChange={(e) => setSearch(e.target.value)}
          className="w-full pl-11 pr-4 py-3 border border-slate-200 rounded-sm focus:outline-none focus:ring-2 focus:ring-indigo-500/20 focus:border-indigo-500 text-sm font-semibold text-slate-700 bg-white"
        />
      </div>
        <div className="bg-white px-4 py-2 rounded-sm border border-slate-100 shadow-sm flex items-center gap-2 text-sm font-bold text-slate-700 whitespace-nowrap">
          <DollarSign className="w-4 h-4 text-emerald-500" />
          <span>Saldo Virtual:</span>
          <span className="text-emerald-600 font-extrabold">
            R$ {user.saldoVirtual.toLocaleString("pt-BR", { minimumFractionDigits: 2 })}
          </span>
        </div>
      </div>

      <div className="flex flex-wrap gap-2">
        {CLASSES.map((c) => (
          <button
            key={c.id}
            type="button"
            onClick={() => setClasse(c.id)}
            className={`text-xs font-bold px-3 py-1.5 rounded-full border transition ${classe === c.id
              ? "bg-indigo-600 border-indigo-600 text-white"
              : "bg-white border-slate-200 text-slate-600 hover:border-indigo-300"}`}
          >
            {c.label}
          </button>
        ))}
      </div>

      {carregandoCotacoes && (
        <p className="text-xs text-slate-400 text-center py-8 animate-pulse">Buscando cotações...</p>
      )}

      <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
        {filtered.map((stock) => {
          const owned = holdings.get(stock.symbol) || 0;
          const isUp = stock.regularMarketChangePercent >= 0;
          const miniHistorico = stock.historico?.length > 1 ? stock.historico : null;

          const contextoFinBot =
            `Ativo: ${stock.symbol} — ${stock.longName}. ` +
            `Preço atual: R$ ${stock.regularMarketPrice.toFixed(2)}. ` +
            `Variação ${ehCripto(stock.classe) ? "em 24h" : "no dia"}: ${stock.regularMarketChangePercent.toFixed(2)}%. ` +
            `Você possui: ${fmtQtd(owned)} unidade(s). ` +
            (ehCripto(stock.classe)
              ? "É uma criptomoeda, negociada 24 horas por dia fora da bolsa. "
              : "É negociado na B3 (Bolsa de Valores brasileira). ") +
            (owned > 0
              ? `Valor da sua posição: R$ ${(owned * stock.regularMarketPrice).toFixed(2)}.`
              : "Você ainda não possui esta ação na carteira.");

          return (
            <div
              key={stock.symbol}
              onClick={() => handleStockClick(stock)}
              data-finbot-context={contextoFinBot}
              className="mi-lift bg-white p-5 rounded-sm border border-slate-100 hover:border-blue-200 hover:shadow-md shadow-sm cursor-pointer flex flex-col justify-between space-y-3"
            >
              <div className="flex justify-between items-start">
                <div>
                  <h3 className="text-base font-extrabold text-slate-800">{stock.symbol}</h3>
                  <p className="text-xs font-semibold text-slate-400">{stock.shortName}</p>
                </div>
                <span
                  className={`inline-flex items-center gap-1 px-2.5 py-0.5 rounded-full text-xs font-bold ${
                    isUp ? "bg-emerald-50 text-emerald-600" : "bg-red-50 text-red-600"
                  }`}
                >
                  {isUp ? <TrendingUp className="w-3 h-3" /> : <TrendingDown className="w-3 h-3" />}
                  {stock.regularMarketChangePercent.toFixed(2)}%
                </span>
              </div>

              <div className="-mx-1">
                {miniHistorico ? (
<ReactApexChart
                  options={{
                    chart: {
                      type: "line",
                      height: 50,
                      sparkline: { enabled: true },
                      animations: { enabled: false },
                      background: "transparent",
                    },
                    stroke: { curve: "smooth", width: 2 },
                    colors: [isUp ? "#10b981" : "#ef4444"],
                    tooltip: { enabled: false },
                  }}
                  series={[{ data: miniHistorico }]}
                  type="line"
                  height={50}
                />
                ) : (
                  <div className="h-[50px] flex items-center justify-center text-[10px] font-semibold text-slate-400">sem histórico ao vivo</div>
                )}
              </div>

              <div className="flex justify-between items-end border-t border-slate-50 pt-2">
                <div>
                  <p className="text-xs font-bold text-slate-400">Preço</p>
                  <p className="text-base font-black text-slate-800">
                    {fmtPreco(stock.regularMarketPrice)}
                  </p>
                  {!stock.cotacaoReal && <p className="text-[10px] font-semibold text-amber-600">preço de referência</p>}
                  {criptoBloqueada && ehCripto(stock.classe) && (
                    <p className="text-[10px] font-semibold text-slate-500 inline-flex items-center gap-1"><Lock className="w-3 h-3" /> bloqueada</p>
                  )}
                </div>
                {owned > 0 && (
                  <span
                    className="text-xs font-bold px-2.5 py-0.5 rounded-full text-white"
                    style={{ background: "#F97316" }}
                  >
                    {fmtQtd(owned)} na carteira
                  </span>
                )}
              </div>
            </div>
          );
        })}
      </div>

      {filtered.length === 0 && (
        !carregandoCotacoes && <p className="text-xs text-slate-400 italic text-center py-8">Nenhum ativo encontrado.</p>
      )}

      {selectedStock && (() => {
        const { series, options, minimo, maximo, variacaoPeriodo, temHistorico } = buildSparklineOptions(selectedStock);
        const isUp = selectedStock.regularMarketChangePercent >= 0;

        return (
          <div className="fixed inset-0 bg-slate-950/40 flex items-center justify-center p-4 z-50 animate-[fadeIn_0.2s_ease-out]">
            <div className="bg-white rounded-sm max-w-md w-full p-6 relative shadow-2xl border border-slate-100 space-y-4 max-h-[90vh] overflow-y-auto">
              <button
                onClick={() => setSelectedStock(null)}
                className="absolute top-4 right-4 text-slate-400 hover:text-slate-600 font-bold text-lg"
              >
                ✕
              </button>

              <div>
                <div className="flex justify-between items-start">
                  <div>
                    <h3 className="text-lg font-bold text-slate-800">{selectedStock.symbol}</h3>
                    <p className="text-xs text-slate-400 mt-0.5">{selectedStock.longName}</p>
                  </div>
                  <span
                    className={`inline-flex items-center gap-1 px-2.5 py-1 rounded-full text-xs font-bold ${
                      isUp ? "bg-emerald-50 text-emerald-600" : "bg-red-50 text-red-600"
                    }`}
                  >
                    {isUp ? <TrendingUp className="w-3 h-3" /> : <TrendingDown className="w-3 h-3" />}
                    {selectedStock.regularMarketChangePercent.toFixed(2)}%
                  </span>
                </div>

                <div className="mt-3">
                  <p className="text-[10px] font-bold text-slate-400 uppercase tracking-wider mb-1">
                    {ehCripto(selectedStock.classe) ? "Últimos 7 dias" : "Último mês"}
                  </p>
                  {temHistorico ? (
                    <>
                      <div className="-mx-2">
                        <ReactApexChart key={`${selectedStock.symbol}-${tema.mode}`} options={options} series={series} type="area" height={150} width="100%" />
                      </div>
                      <div className="grid grid-cols-3 gap-2 text-center">
                        <div className="bg-slate-50 rounded-sm py-1.5">
                          <p className="text-[10px] font-bold text-slate-400 uppercase">Mínima</p>
                          <p className="text-xs font-extrabold text-slate-700">{fmtPreco(minimo)}</p>
                        </div>
                        <div className="bg-slate-50 rounded-sm py-1.5">
                          <p className="text-[10px] font-bold text-slate-400 uppercase">Máxima</p>
                          <p className="text-xs font-extrabold text-slate-700">{fmtPreco(maximo)}</p>
                        </div>
                        <div className="bg-slate-50 rounded-sm py-1.5">
                          <p className="text-[10px] font-bold text-slate-400 uppercase">No período</p>
                          <p className={`text-xs font-extrabold ${variacaoPeriodo >= 0 ? "text-emerald-600" : "text-red-600"}`}>
                            {variacaoPeriodo >= 0 ? "+" : ""}{variacaoPeriodo.toFixed(2)}%
                          </p>
                        </div>
                      </div>
                    </>
                  ) : (
                    <p className="text-xs text-slate-500 bg-slate-50 border border-slate-100 rounded-sm p-3">
                      Sem cotação ao vivo para este ativo agora: o preço mostrado é uma referência e não há histórico para exibir.
                    </p>
                  )}
                </div>
              </div>

              {error && (
                <div className="bg-red-50 text-red-700 p-2.5 rounded-sm text-center text-xs font-bold border border-red-100">
                  {error}
                </div>
              )}

              {successMsg && (
                <div className="bg-emerald-50 text-emerald-800 p-2.5 rounded-sm text-center text-xs font-bold border border-emerald-100">
                  {successMsg}
                </div>
              )}

              <div className="flex border-b border-slate-100 pb-1">
                <button
                  type="button"
                  onClick={() => { setTradeTab("buy"); setQty(qtdInicial(selectedStock)); setError(""); setRefletindo(false); }}
                  className={`w-1/2 pb-2 text-xs font-bold text-center border-b-2 transition ${
                    tradeTab === "buy" ? "border-indigo-600 text-indigo-600" : "border-transparent text-slate-400"
                  }`}
                >
                  Comprar
                </button>
                <button
                  type="button"
                  disabled={currentOwned === 0}
                  onClick={() => { setTradeTab("sell"); setQty(Math.min(currentOwned, qtdInicial(selectedStock))); setError(""); setRefletindo(false); }}
                  className={`w-1/2 pb-2 text-xs font-bold text-center border-b-2 transition disabled:opacity-40 ${
                    tradeTab === "sell" ? "border-red-500 text-red-600" : "border-transparent text-slate-400"
                  }`}
                >
                  Vender {currentOwned > 0 && `(${fmtQtd(currentOwned)})`}
                </button>
              </div>

              {tradeTab === "buy" && criptoBloqueada && ehCripto(selectedStock.classe) ? (
                <div className="space-y-3">
                  <FichaAtivo codigo={selectedStock.symbol} />
                  <div className="bg-slate-50 border border-slate-200 rounded-sm p-4 flex gap-3">
                    <Lock className="w-5 h-5 text-slate-400 shrink-0 mt-0.5" />
                    <div className="text-xs text-slate-600 leading-relaxed space-y-1">
                      <p className="font-bold text-slate-800">Criptomoedas ainda estão bloqueadas</p>
                      <p>
                        Conclua a aula “{criptoBloqueada.licaoTitulo}” para negociar. Antes de comprar um ativo tão
                        arriscado, vale entender como ele funciona e como evitar golpes.
                      </p>
                    </div>
                  </div>
                </div>
              ) : refletindo && tradeTab === "sell" ? (
                <ReflexaoVenda
                  venda={{
                    ativo: selectedStock.symbol,
                    quantidade: qty,
                    quantidadeEmCarteira: currentOwned,
                    precoMedio: posicoes.get(selectedStock.symbol)?.avgPrice || selectedStock.regularMarketPrice,
                    precoAtual: selectedStock.regularMarketPrice,
                    pesoCarteira: (() => {
                      const total = [...posicoes.values()].reduce((s, p) => s + p.quantity * precoDe(p.stockCode, p.avgPrice), 0);
                      return total > 0 ? (currentOwned * selectedStock.regularMarketPrice / total) * 100 : 0;
                    })(),
                  }}
                  enviando={enviando}
                  onConfirmar={executarOperacao}
                  onCancelar={() => setRefletindo(false)}
                />
              ) : (
              <form onSubmit={handleTradeSubmit} className="space-y-4">
                {tradeTab === "buy" && (
                  <>
                    <FichaAtivo codigo={selectedStock.symbol} />
                    <ListaAvisos
                      avisos={analisarCompra({
                        codigo: selectedStock.symbol,
                        valorOrdem: totalCost,
                        saldo: user.saldoVirtual,
                        posicoes: [...posicoes.values()],
                        precoDe,
                      })}
                    />
                  </>
                )}
                <div className="bg-slate-50 p-3 rounded-sm space-y-1 text-xs text-slate-500">
                  <div className="flex justify-between">
                    <span>Preço unitário:</span>
                    <span className="font-bold text-slate-800">{fmtPreco(selectedStock.regularMarketPrice)}</span>
                  </div>
                  <div className="flex justify-between">
                    <span>Saldo disponível:</span>
                    <span className="font-bold text-slate-800">
                      R$ {user.saldoVirtual.toLocaleString("pt-BR", { minimumFractionDigits: 2 })}
                    </span>
                  </div>
                </div>

                <div>
                  <label className="block text-[10px] font-bold text-slate-500 uppercase tracking-wider mb-1">
                    Quantidade
                  </label>
                  <input
                    type="number"
                    required
                    min={ehCripto(selectedStock.classe) ? 0.000001 : 1}
                    step={ehCripto(selectedStock.classe) ? "any" : 1}
                    max={tradeTab === "sell" ? currentOwned : 99999}
                    className="w-full px-3 py-2 border border-slate-200 rounded-sm focus:outline-none focus:ring-2 focus:ring-indigo-500/20 focus:border-indigo-500 text-sm font-semibold"
                    value={qty}
                    onChange={(e) => setQty(ehCripto(selectedStock.classe)
                      ? Math.max(0, parseFloat(e.target.value) || 0)
                      : Math.max(1, parseInt(e.target.value) || 1))}
                  />
                </div>

                <div className="flex justify-between items-center bg-indigo-50/50 p-3 rounded-sm border border-indigo-100 text-xs">
                  <span className="font-bold text-indigo-800">Total geral:</span>
                  <span className="font-black text-indigo-800 text-sm">
                    R$ {totalCost.toLocaleString("pt-BR", { minimumFractionDigits: 2 })}
                  </span>
                </div>

                <button
                  type="submit"
                  className={`w-full font-bold py-2.5 rounded-sm text-xs shadow-md transition ${
                    tradeTab === "buy"
                      ? "bg-indigo-600 hover:bg-indigo-700 text-white"
                      : "bg-red-600 hover:bg-red-700 text-white"
                  }`}
                >
                  {tradeTab === "buy" ? (enviando ? "Comprando..." : "Confirmar Compra") : "Continuar"}
                </button>
              </form>
              )}
            </div>
          </div>
        );
      })()}
    </div>
  );
}

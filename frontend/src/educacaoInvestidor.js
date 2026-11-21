export const RISCO = ["", "Muito baixo", "Baixo", "Médio", "Alto", "Muito alto"];

export const ATIVOS = {
  DEMO3: { classe: "Ação (fictícia)", setor: "Demonstração", risco: 3,
    sobre: "Empresa fictícia de treino que saiu do Mercado. Se você tem ações dela, ainda pode vendê-las pela Carteira." },
  FAKE4: { classe: "Ação (fictícia)", setor: "Demonstração", risco: 4,
    sobre: "Empresa fictícia de treino que saiu do Mercado. Se você tem ações dela, ainda pode vendê-las pela Carteira." },
  TEST11: { classe: "Fundo imobiliário (fictício)", setor: "Imobiliário", risco: 2,
    sobre: "Fundo fictício de treino que saiu do Mercado. Se você tem cotas, ainda pode vendê-las pela Carteira." },
  PETR4: { classe: "Ação preferencial (PN)", setor: "Petróleo e gás", risco: 4,
    sobre: "Ações PN têm prioridade nos dividendos, mas não votam em assembleia. O resultado da Petrobras depende do preço do petróleo e de decisões do governo, que é o acionista controlador." },
  VALE3: { classe: "Ação ordinária (ON)", setor: "Mineração", risco: 4,
    sobre: "Ações ON dão direito a voto. O lucro da Vale acompanha o preço do minério de ferro, muito ligado à demanda da China." },
  ITUB4: { classe: "Ação preferencial (PN)", setor: "Bancos", risco: 3,
    sobre: "Grandes bancos costumam ter lucros mais estáveis e pagar dividendos com frequência, mas sofrem quando a inadimplência sobe." },
  ABEV3: { classe: "Ação ordinária (ON)", setor: "Bebidas e consumo", risco: 3,
    sobre: "Empresas de consumo básico tendem a vender de forma mais estável, mesmo quando a economia desacelera." },
  MGLU3: { classe: "Ação ordinária (ON)", setor: "Varejo", risco: 5,
    sobre: "Varejo depende do consumo e do crédito: com juros altos, as vendas e a ação costumam sofrer. É um papel conhecido por oscilar muito." },
  BBAS3: { classe: "Ação ordinária (ON)", setor: "Bancos", risco: 3,
    sobre: "Banco controlado pelo governo, forte no crédito agrícola. Costuma pagar bons dividendos, mas pode sofrer interferência política." },
  WEGE3: { classe: "Ação ordinária (ON)", setor: "Bens industriais", risco: 3,
    sobre: "Fabricante de motores e equipamentos elétricos com vendas no mundo todo. É um exemplo de empresa que cresce reinvestindo o lucro." },
  TAEE11: { classe: "Unit (ações ON + PN)", setor: "Energia elétrica", risco: 2,
    sobre: "Transmissoras de energia têm receita definida em contratos longos, por isso são vistas como pagadoras estáveis de dividendos." },
  MXRF11: { classe: "Fundo imobiliário (papel)", setor: "Imobiliário", risco: 2,
    sobre: "FII de papel: investe em títulos de dívida do setor imobiliário (CRIs). Os rendimentos mensais acompanham juros e inflação." },
  HGLG11: { classe: "Fundo imobiliário (tijolo)", setor: "Imobiliário", risco: 2,
    sobre: "FII de tijolo: é dono de galpões logísticos alugados para empresas. O rendimento vem dos aluguéis, pagos todo mês." },
  KNRI11: { classe: "Fundo imobiliário (tijolo)", setor: "Imobiliário", risco: 2,
    sobre: "FII híbrido de tijolo: tem lajes corporativas e galpões. Diversificar imóveis reduz o risco de um inquilino sair." },
  BTC: { classe: "Criptomoeda", setor: "Cripto", risco: 5,
    sobre: "O Bitcoin não tem empresa nem lucro por trás: o preço depende só de oferta e demanda. Pode cair mais de 50% em meses. Pode ser comprado em frações." },
  ETH: { classe: "Criptomoeda", setor: "Cripto", risco: 5,
    sobre: "O Ethereum é a moeda de uma rede onde rodam contratos inteligentes. É ainda mais volátil que o Bitcoin. Pode ser comprado em frações." },
  SOL: { classe: "Criptomoeda", setor: "Cripto", risco: 5,
    sobre: "Solana é uma rede mais nova e rápida. Projetos novos têm potencial de alta e risco ainda maior de queda. Pode ser comprado em frações." },
};

export const infoAtivo = (codigo) =>
  ATIVOS[codigo] || { classe: "Ação", setor: "Outros", risco: 3, sobre: "Sem ficha cadastrada para este ativo." };

export const MOTIVOS_VENDA = [
  { id: "precisa_dinheiro", label: "Preciso do dinheiro" },
  { id: "caiu_medo", label: "Caiu e estou com medo" },
  { id: "subiu_lucro", label: "Subiu e quero garantir o lucro" },
  { id: "oportunidade", label: "Achei um investimento melhor" },
  { id: "rebalancear", label: "Quero rebalancear a carteira" },
  { id: "noticia", label: "Vi uma notícia ou dica" },
  { id: "outro", label: "Outro motivo" },
];

export function calcularPosicoes(transacoes) {
  const mapa = new Map();
  for (const tx of [...transacoes].reverse()) {
    const p = mapa.get(tx.stockCode) || { stockCode: tx.stockCode, stockName: tx.stockName, quantity: 0, avgPrice: 0, totalInvested: 0 };
    if (tx.transactionType === "buy") {
      p.quantity += tx.quantity;
      p.totalInvested += tx.totalValue;
      p.avgPrice = p.quantity > 0 ? p.totalInvested / p.quantity : 0;
    } else {
      p.quantity -= tx.quantity;
      p.totalInvested = p.quantity * p.avgPrice;
    }
    if (p.quantity > 0) mapa.set(tx.stockCode, p);
    else mapa.delete(tx.stockCode);
  }
  return mapa;
}

const pct = (v) => `${Math.round(v)}%`;

export function diagnosticarCarteira(posicoes, precoDe, saldo) {
  const itens = posicoes.map((p) => ({ ...p, valor: p.quantity * precoDe(p.stockCode, p.avgPrice), info: infoAtivo(p.stockCode) }));
  const totalAcoes = itens.reduce((s, i) => s + i.valor, 0);
  if (totalAcoes <= 0) return null;

  const pontos = [];
  let nota = 100;

  const maior = itens.reduce((a, b) => (b.valor > a.valor ? b : a));
  const pesoMaior = (maior.valor / totalAcoes) * 100;
  if (itens.length === 1) {
    nota -= 35;
    pontos.push({ tipo: "alerta", titulo: "Tudo em um só ativo",
      texto: `100% das suas ações estão em ${maior.stockCode}. Se ele cair, a carteira inteira cai junto. Diversificar entre empresas de setores diferentes reduz esse risco específico (Markowitz, 1952).` });
  } else if (pesoMaior > 50) {
    nota -= 25;
    pontos.push({ tipo: "alerta", titulo: "Concentração alta",
      texto: `${pct(pesoMaior)} da carteira está em ${maior.stockCode}. Um único ativo acima da metade da carteira deixa você muito exposto ao que acontecer com ele.` });
  } else if (pesoMaior > 30) {
    nota -= 10;
    pontos.push({ tipo: "atencao", titulo: "Concentração moderada",
      texto: `${maior.stockCode} representa ${pct(pesoMaior)} da carteira. Não é um problema, mas vale acompanhar para não crescer demais.` });
  } else {
    pontos.push({ tipo: "ok", titulo: "Peso bem distribuído",
      texto: `Nenhum ativo passa de ${pct(pesoMaior)} da carteira. Assim, um resultado ruim isolado pesa menos no total.` });
  }

  const setores = new Set(itens.map((i) => i.info.setor));
  if (itens.length > 1 && setores.size === 1) {
    nota -= 20;
    pontos.push({ tipo: "alerta", titulo: "Um setor só",
      texto: `Todos os seus ativos são do setor "${[...setores][0]}". Empresas do mesmo setor costumam subir e cair juntas, então ter vários ativos iguais diversifica pouco.` });
  } else if (setores.size >= 3) {
    pontos.push({ tipo: "ok", titulo: `${setores.size} setores diferentes`,
      texto: "Setores diferentes reagem de formas diferentes à economia. Isso suaviza as oscilações da carteira." });
  } else if (itens.length > 1) {
    nota -= 8;
    pontos.push({ tipo: "atencao", titulo: "Poucos setores",
      texto: `Sua carteira tem ${setores.size} setores. Incluir outro setor ajudaria a diversificar.` });
  }

  const riscoMedio = itens.reduce((s, i) => s + i.info.risco * i.valor, 0) / totalAcoes;
  if (riscoMedio >= 3.8) {
    nota -= 10;
    pontos.push({ tipo: "atencao", titulo: "Risco alto",
      texto: "A maior parte do dinheiro está em ativos de risco alto. Eles podem render mais, mas também oscilam muito. Combine isso com o seu prazo e o seu perfil de investidor." });
  }

  const pesoCripto = (itens.filter((i) => i.info.setor === "Cripto").reduce((s, i) => s + i.valor, 0) / totalAcoes) * 100;
  if (pesoCripto > 20) {
    nota -= 15;
    pontos.push({ tipo: "alerta", titulo: "Muita cripto",
      texto: `${pct(pesoCripto)} da carteira está em criptomoedas, que podem cair mais de 50% em poucos meses. Muitos educadores financeiros sugerem que a parte em cripto seja pequena, só o que você aceita perder.` });
  }

  const noVermelho = itens.filter((i) => precoDe(i.stockCode, i.avgPrice) < i.avgPrice * 0.9);
  if (noVermelho.length > 0) {
    pontos.push({ tipo: "dica", titulo: "Ativos em queda",
      texto: `${noVermelho.map((i) => i.stockCode).join(", ")} ${noVermelho.length > 1 ? "estão" : "está"} mais de 10% abaixo do preço médio. Antes de decidir, pergunte-se se o motivo da compra mudou ou só o preço. A aversão à perda costuma levar a decisões por impulso.` });
  }

  const patrimonio = saldo + totalAcoes;
  const caixa = patrimonio > 0 ? (saldo / patrimonio) * 100 : 0;
  if (caixa < 10) {
    pontos.push({ tipo: "dica", titulo: "Pouco dinheiro livre",
      texto: `Só ${pct(caixa)} do seu patrimônio está disponível. Na vida real, o recomendado é ter primeiro uma reserva de emergência em renda fixa com liquidez diária e só então investir em ações.` });
  }

  nota = Math.max(0, Math.min(100, nota));
  const nivel = nota >= 80 ? "Boa" : nota >= 55 ? "Razoável" : "Precisa de atenção";
  return { nota, nivel, pontos, setores: setores.size, ativos: itens.length };
}

export function analisarCompra({ codigo, valorOrdem, saldo, posicoes, precoDe }) {
  const avisos = [];
  const info = infoAtivo(codigo);
  const totalAcoes = posicoes.reduce((s, p) => s + p.quantity * precoDe(p.stockCode, p.avgPrice), 0);
  const atual = posicoes.find((p) => p.stockCode === codigo);
  const valorAtual = atual ? atual.quantity * precoDe(codigo, atual.avgPrice) : 0;
  const novoPeso = ((valorAtual + valorOrdem) / (totalAcoes + valorOrdem)) * 100;

  if (posicoes.length === 0) {
    avisos.push({ tipo: "dica", texto: "É o seu primeiro investimento. Comece com um valor pequeno e, nas próximas compras, pense em diversificar entre setores." });
  } else if (novoPeso > 50) {
    avisos.push({ tipo: "alerta", texto: `Depois desta compra, ${codigo} vai representar ${pct(novoPeso)} das suas ações. Concentrar tanto em um ativo aumenta o risco da carteira.` });
  } else if (!atual && !posicoes.some((p) => infoAtivo(p.stockCode).setor === info.setor)) {
    avisos.push({ tipo: "ok", texto: `Boa diversificação: você ainda não tem nada do setor "${info.setor}".` });
  }

  if (saldo > 0 && valorOrdem / saldo > 0.5) {
    avisos.push({ tipo: "alerta", texto: `Esta compra usa ${pct((valorOrdem / saldo) * 100)} do seu saldo de uma vez. Comprar aos poucos (preço médio) reduz o risco de entrar num momento ruim.` });
  }
  if (info.risco >= 4) {
    avisos.push({ tipo: "atencao", texto: `Risco ${RISCO[info.risco].toLowerCase()}: o preço deste ativo pode oscilar bastante. Invista só o que você não vai precisar no curto prazo.` });
  }
  return avisos;
}

export const ehCripto = (classe) => classe === "cripto";

export const fmtQtd = (q) =>
  Number(q).toLocaleString("pt-BR", { maximumFractionDigits: Number.isInteger(Number(q)) ? 0 : 6 });

export const fmtPreco = (v) =>
  "R$ " + Number(v).toLocaleString("pt-BR", { minimumFractionDigits: 2, maximumFractionDigits: 2 });

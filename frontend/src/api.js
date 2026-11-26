const BASE_URL = (
  import.meta.env.VITE_API_URL || `${window.location.protocol}//${window.location.hostname}:8080`
).replace(/\/$/, "");

export function urlDaApi(caminho) {
  return caminho && caminho.startsWith("/") ? `${BASE_URL}${caminho}` : caminho;
}

async function request(endpoint, options = {}) {
  const token = localStorage.getItem("token");

  const headers = {
    "Content-Type": "application/json",
    ...(token ? { "Authorization": `Bearer ${token}` } : {}),
    ...options.headers,
  };

  const response = await fetch(`${BASE_URL}${endpoint}`, {
    ...options,
    headers,
  });

  if (!response.ok) {
    const errorText = await response.text();
    throw new Error(errorText || `Erro: ${response.status}`);
  }

  const text = await response.text();
  return text ? JSON.parse(text) : {};
}

/**
 * POST que recebe Server-Sent Events. Chama onEvent(nome, dados) para cada evento,
 * com os dados já convertidos de JSON. Aceita um AbortSignal para interromper.
 */
async function stream(endpoint, body, { onEvent, signal } = {}) {
  const token = localStorage.getItem("token");
  const response = await fetch(`${BASE_URL}${endpoint}`, {
    method: "POST",
    headers: {
      "Content-Type": "application/json",
      Accept: "text/event-stream",
      ...(token ? { Authorization: `Bearer ${token}` } : {}),
    },
    body: JSON.stringify(body),
    signal,
  });

  if (!response.ok) {
    const errorText = await response.text();
    throw new Error(errorText || `Erro: ${response.status}`);
  }

  const reader = response.body.getReader();
  const decoder = new TextDecoder();
  let buffer = "";

  function processar(bloco) {
    let nome = "message";
    const dados = [];
    for (const linha of bloco.split(/\r?\n/)) {
      if (linha.startsWith("event:")) nome = linha.slice(6).trim();
      else if (linha.startsWith("data:")) dados.push(linha.slice(5).replace(/^ /, ""));
    }
    if (dados.length === 0) return;
    const texto = dados.join("\n");
    let valor = texto;
    try {
      valor = JSON.parse(texto);
    } catch {
      // dado que não é JSON segue como texto
    }
    onEvent?.(nome, valor);
  }

  for (;;) {
    const { value, done } = await reader.read();
    if (done) break;
    buffer += decoder.decode(value, { stream: true });
    let fim;
    while ((fim = buffer.search(/\r?\n\r?\n/)) !== -1) {
      const separador = buffer.slice(fim).match(/^\r?\n\r?\n/)[0];
      processar(buffer.slice(0, fim));
      buffer = buffer.slice(fim + separador.length);
    }
  }
  if (buffer.trim()) processar(buffer);
}

export const api = {
  stream,
  get: (endpoint) => request(endpoint, { method: "GET" }),
  post: (endpoint, body) => request(endpoint, { method: "POST", body: JSON.stringify(body) }),
  put: (endpoint, body, params = "") => {
    const query = params ? `?${params}` : "";
    return request(`${endpoint}${query}`, { method: "PUT", body: JSON.stringify(body) });
  },
  delete: (endpoint) => request(endpoint, { method: "DELETE" }),
};

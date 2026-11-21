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

export const api = {
  get: (endpoint) => request(endpoint, { method: "GET" }),
  post: (endpoint, body) => request(endpoint, { method: "POST", body: JSON.stringify(body) }),
  put: (endpoint, body, params = "") => {
    const query = params ? `?${params}` : "";
    return request(`${endpoint}${query}`, { method: "PUT", body: JSON.stringify(body) });
  },
  delete: (endpoint) => request(endpoint, { method: "DELETE" }),
};

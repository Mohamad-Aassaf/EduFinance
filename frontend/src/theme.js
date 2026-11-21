import { useSyncExternalStore } from "react";

function subscribe(callback) {
  const observer = new MutationObserver(callback);
  observer.observe(document.documentElement, { attributes: true, attributeFilter: ["class"] });
  return () => observer.disconnect();
}

export function useDarkMode() {
  return useSyncExternalStore(subscribe, () => document.documentElement.classList.contains("dark"));
}

export function chartTheme(dark) {
  return dark
    ? { mode: "dark", text: "#e2e8f0", muted: "#94a3b8", grid: "rgba(148, 163, 184, 0.15)" }
    : { mode: "light", text: "#1e293b", muted: "#94a3b8", grid: "#f1f5f9" };
}

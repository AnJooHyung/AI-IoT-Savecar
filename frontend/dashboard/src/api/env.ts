const trimTrailingSlash = (value: string) => value.replace(/\/+$/, "");

export const env = {
  backendBaseUrl: trimTrailingSlash(
    import.meta.env.VITE_BACKEND_BASE_URL || "http://localhost:8080",
  ),
  simulatorBaseUrl: trimTrailingSlash(
    import.meta.env.VITE_SIMULATOR_BASE_URL || "http://localhost:8000",
  ),
  vehicleId: import.meta.env.VITE_VEHICLE_ID || "DIESEL-001",
  useMock: import.meta.env.VITE_USE_MOCK === "true",
  wsUrl: trimTrailingSlash(import.meta.env.VITE_WS_URL || "http://localhost:8080/ws"),
};

export const dashboardTopics = {
  telemetry: "/topic/telemetry/light",
  diagnosis: "/topic/dashboard",
} as const;

export const buildDashboardApiUrl = (path: string) =>
  `${env.backendBaseUrl}/api/dashboard${path}`;

export const buildWebSocketUrl = () => {
  const hasDashboardPath = /\/dashboard$/.test(env.wsUrl);
  const base = hasDashboardPath ? env.wsUrl : `${env.wsUrl}/dashboard`;

  if (base.startsWith("https://")) {
    return `wss://${base.slice("https://".length)}`;
  }

  if (base.startsWith("http://")) {
    return `ws://${base.slice("http://".length)}`;
  }

  return base;
};

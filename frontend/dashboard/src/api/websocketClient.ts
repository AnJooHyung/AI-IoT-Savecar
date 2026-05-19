import { Client } from "@stomp/stompjs";
import { createMockTelemetryStream } from "../data/mockTelemetry";
import { mockDiagnosis } from "../data/mockDiagnosis";
import type { DiagnosisPayload } from "../types/diagnosis";
import type { LightTelemetry } from "../types/telemetry";

type ClientCallbacks = {
  onTelemetry: (telemetry: LightTelemetry) => void;
  onDiagnosis: (diagnosis: DiagnosisPayload) => void;
};

let triggerMockDiagnosisInternal: (() => void) | null = null;

const toBrokerUrl = (rawEndpoint: string) => {
  if (rawEndpoint.startsWith("ws://") || rawEndpoint.startsWith("wss://")) {
    return rawEndpoint;
  }

  if (rawEndpoint.startsWith("http://")) {
    return `ws://${rawEndpoint.slice("http://".length)}`;
  }

  if (rawEndpoint.startsWith("https://")) {
    return `wss://${rawEndpoint.slice("https://".length)}`;
  }

  const protocol = window.location.protocol === "https:" ? "wss:" : "ws:";
  const host = window.location.host;
  const path = rawEndpoint.startsWith("/") ? rawEndpoint : `/${rawEndpoint}`;
  return `${protocol}//${host}${path}`;
};

export const triggerMockDiagnosis = () => {
  triggerMockDiagnosisInternal?.();
};

export const initializeWebsocketClient = ({
  onTelemetry,
  onDiagnosis,
}: ClientCallbacks): (() => void) => {
  const useMock = import.meta.env.VITE_USE_MOCK === "true";

  if (useMock) {
    const stopTelemetry = createMockTelemetryStream(onTelemetry);
    const diagnosisTimer = window.setTimeout(() => {
      onDiagnosis(mockDiagnosis);
    }, 5000);

    triggerMockDiagnosisInternal = () => onDiagnosis(structuredClone(mockDiagnosis));

    return () => {
      stopTelemetry();
      window.clearTimeout(diagnosisTimer);
      triggerMockDiagnosisInternal = null;
    };
  }

  const endpoint = toBrokerUrl(import.meta.env.VITE_WS_URL || "ws://localhost:8080/ws");
  let client: Client | null = null;

  try {
    client = new Client({
      brokerURL: endpoint,
      reconnectDelay: 4000,
    });

    client.onConnect = () => {
      client?.subscribe("/topic/telemetry/light", (message) => {
        try {
          const payload = JSON.parse(message.body) as Partial<LightTelemetry>;
          if (
            typeof payload.speed !== "number" ||
            typeof payload.rpm !== "number" ||
            typeof payload.gear !== "string"
          ) {
            console.warn("Invalid telemetry payload received.", payload);
            return;
          }

          onTelemetry({
            speed: payload.speed,
            rpm: payload.rpm,
            gear: payload.gear,
          });
        } catch (error) {
          console.warn("Failed to parse telemetry payload.", error);
        }
      });

      client?.subscribe("/topic/diagnosis", (message) => {
        try {
          const payload = JSON.parse(message.body) as DiagnosisPayload;
          onDiagnosis(payload);
        } catch (error) {
          console.warn("Failed to parse diagnosis payload.", error);
        }
      });
    };

    client.onStompError = () => {
      console.warn("STOMP error received.");
    };

    client.onWebSocketError = () => {
      console.warn("WebSocket connection failed.");
    };

    client.activate();
  } catch (error) {
    console.warn("WebSocket client initialization failed.", error);
  }

  return () => {
    triggerMockDiagnosisInternal = null;
    client?.deactivate();
  };
};

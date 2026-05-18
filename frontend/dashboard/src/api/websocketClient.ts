import { Client } from "@stomp/stompjs";
import SockJS from "sockjs-client";
import { createMockTelemetryStream } from "../data/mockTelemetry";
import { mockDiagnosis } from "../data/mockDiagnosis";
import type { DiagnosisPayload } from "../types/diagnosis";
import type { LightTelemetry } from "../types/telemetry";

type ClientCallbacks = {
  onTelemetry: (telemetry: LightTelemetry) => void;
  onDiagnosis: (diagnosis: DiagnosisPayload) => void;
};

let triggerMockDiagnosisInternal: (() => void) | null = null;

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

  const rawEndpoint = import.meta.env.VITE_WS_URL || "/ws";
  const endpoint = rawEndpoint.replace(/^ws/i, "http");
  let client: Client | null = null;

  try {
    client = new Client({
      webSocketFactory: () => new SockJS(endpoint),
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

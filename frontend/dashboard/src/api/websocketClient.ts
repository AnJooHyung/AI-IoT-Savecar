import { Client } from "@stomp/stompjs";
import { createMockTelemetryStream } from "../data/mockTelemetry";
import { mockDiagnosis } from "../data/mockDiagnosis";
import type { DiagnosisPayload } from "../types/diagnosis";
import type { LightTelemetry, VehicleStatus } from "../types/telemetry";
import {
  mapBackendStatus,
  mapDiagnosisPushToDiagnosis,
  mapTelemetryMessageToTelemetry,
  type BackendDiagnosisPushMessage,
  type BackendLightTelemetryMessage,
} from "./adapters";
import { buildWebSocketUrl, dashboardTopics, env } from "./env";

type ClientCallbacks = {
  onTelemetry: (telemetry: LightTelemetry) => void;
  onStatus: (status: VehicleStatus, diagnosis: DiagnosisPayload | null) => void;
};

let triggerMockDiagnosisInternal: (() => void) | null = null;

export const triggerMockDiagnosis = () => {
  triggerMockDiagnosisInternal?.();
};

export const initializeWebsocketClient = ({
  onTelemetry,
  onStatus,
}: ClientCallbacks): (() => void) => {
  const useMock = env.useMock;

  if (useMock) {
    const stopTelemetry = createMockTelemetryStream(onTelemetry);
    const diagnosisTimer = window.setTimeout(() => {
      onStatus(mockDiagnosis.status, structuredClone(mockDiagnosis));
    }, 5000);

    triggerMockDiagnosisInternal = () => onStatus(mockDiagnosis.status, structuredClone(mockDiagnosis));

    return () => {
      stopTelemetry();
      window.clearTimeout(diagnosisTimer);
      triggerMockDiagnosisInternal = null;
    };
  }

  const client = new Client({
    brokerURL: buildWebSocketUrl(),
    reconnectDelay: 5000,
  });

  client.onConnect = () => {
    client.subscribe(dashboardTopics.telemetry, (message) => {
      try {
        const payload = JSON.parse(message.body) as BackendLightTelemetryMessage;
        if (payload.vehicleId === env.vehicleId) {
          onTelemetry(mapTelemetryMessageToTelemetry(payload));
        }
      } catch (error) {
        console.warn("Failed to parse telemetry topic payload.", error);
      }
    });

    client.subscribe(dashboardTopics.diagnosis, (message) => {
      try {
        const payload = JSON.parse(message.body) as BackendDiagnosisPushMessage;
        if (payload.telemetry?.vehicleId === env.vehicleId) {
          onTelemetry(mapTelemetryMessageToTelemetry(payload.telemetry));
        }

        if (payload.diagnosis?.vehicleId === env.vehicleId) {
          onStatus(mapBackendStatus(payload.diagnosis), mapDiagnosisPushToDiagnosis(payload));
        }
      } catch (error) {
        console.warn("Failed to parse diagnosis topic payload.", error);
      }
    });
  };

  client.onStompError = (frame) => {
    console.warn("WebSocket connection failed.", frame.headers.message);
  };

  client.onWebSocketError = () => {
    console.warn("WebSocket transport connection failed.");
  };

  client.activate();

  return () => {
    triggerMockDiagnosisInternal = null;
    client.deactivate();
  };
};

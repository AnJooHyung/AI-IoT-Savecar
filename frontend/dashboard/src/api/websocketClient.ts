import { Client, type IFrame, type StompSubscription } from "@stomp/stompjs";
import type { DiagnosisRecordDetail } from "../types/diagnosis";
import type { ConnectionStatus, LightTelemetry } from "../types/telemetry";

type ClientCallbacks = {
  onTelemetry: (telemetry: LightTelemetry) => void;
  onDiagnosis: (diagnosis: DiagnosisRecordDetail) => void | Promise<void>;
  onConnectionStatusChange?: (status: ConnectionStatus) => void;
  onError?: (message: string) => void;
};

const parseTelemetry = (rawMessage: string): LightTelemetry => {
  const payload = JSON.parse(rawMessage) as Partial<LightTelemetry>;

  if (
    typeof payload.speed !== "number" ||
    typeof payload.rpm !== "number" ||
    typeof payload.gear !== "string"
  ) {
    throw new Error("실시간 주행 데이터 형식이 올바르지 않습니다.");
  }

  return {
    speed: payload.speed,
    rpm: payload.rpm,
    gear: payload.gear,
  } as LightTelemetry;
};

const parseDiagnosis = (rawMessage: string) =>
  JSON.parse(rawMessage) as DiagnosisRecordDetail;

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
<<<<<<< HEAD
=======

export const triggerMockDiagnosis = () => {
  // Mock mode is intentionally unused in the current integration.
};

export const scheduleMockManualDiagnosis = (_diagnosis: DiagnosisRecordDetail) => {
  // Mock mode is intentionally unused in the current integration.
};
>>>>>>> 49bf99d25c00e998b75cbb1ac18e73cf34c039d0

export const initializeWebsocketClient = ({
  onTelemetry,
  onDiagnosis,
  onConnectionStatusChange,
  onError,
}: ClientCallbacks): (() => void) => {
  const useMock = import.meta.env.VITE_USE_MOCK === "true";

  if (useMock) {
    onConnectionStatusChange?.("connected");
    return () => {
      onConnectionStatusChange?.("idle");
    };
  }

  onConnectionStatusChange?.("connecting");

  const endpoint = toBrokerUrl(
    import.meta.env.VITE_BACKEND_WS_URL ||
      import.meta.env.VITE_WS_URL ||
      `ws://${window.location.hostname || "127.0.0.1"}:8080/ws`,
  );
<<<<<<< HEAD

=======
>>>>>>> 49bf99d25c00e998b75cbb1ac18e73cf34c039d0
  const subscriptions: StompSubscription[] = [];
  const client = new Client({
    brokerURL: endpoint,
    reconnectDelay: 4000,
  });

  client.onConnect = () => {
    onConnectionStatusChange?.("connected");

    subscriptions.push(
      client.subscribe("/topic/telemetry/light", (message) => {
        try {
          onTelemetry(parseTelemetry(message.body));
        } catch (error) {
          console.warn("Failed to parse telemetry payload.", error);
          onError?.("실시간 주행 데이터를 처리하지 못했습니다.");
        }
      }),
    );

    subscriptions.push(
      client.subscribe("/topic/diagnosis", (message) => {
        try {
          void onDiagnosis(parseDiagnosis(message.body));
        } catch (error) {
          console.warn("Failed to parse diagnosis payload.", error);
          onError?.("실시간 진단 결과를 처리하지 못했습니다.");
        }
      }),
    );
  };

  client.onStompError = (frame: IFrame) => {
    console.warn("STOMP error received.", frame);
    onConnectionStatusChange?.("error");
    onError?.("진단 서버와의 메시지 연결에 실패했습니다. 잠시 후 다시 시도해 주세요.");
  };

  client.onWebSocketError = (event) => {
    console.warn("WebSocket connection failed.", event);
    onConnectionStatusChange?.("error");
    onError?.("실시간 진단 서버에 연결하지 못했습니다. 서버 주소를 확인해 주세요.");
  };

  client.onWebSocketClose = () => {
    onConnectionStatusChange?.("connecting");
  };

  client.onDisconnect = () => {
    onConnectionStatusChange?.("idle");
  };

  client.activate();

  return () => {
    subscriptions.forEach((subscription) => subscription.unsubscribe());
    void client.deactivate();
    onConnectionStatusChange?.("idle");
  };
};

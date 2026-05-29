export type Gear = "P" | "R" | "N" | "D";

export type LightTelemetry = {
  speed: number;
  rpm: number;
  gear: Gear;
};

export type VehicleStatus = "NORMAL" | "WATCH";

export type ConnectionStatus = "idle" | "connecting" | "connected" | "error";

export type DashboardScreen =
  | "MAIN_DASHBOARD"
  | "DIAGNOSIS_HISTORY"
  | "WATCH_ALERT"
  | "AI_SELF_CHECK"
  | "CHECK_COMPLETE"
  | "RESULT_GUIDE";

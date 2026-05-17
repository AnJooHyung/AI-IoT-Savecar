import type { DiagnosisPayload } from "../types/diagnosis";
import type { LightTelemetry, VehicleStatus } from "../types/telemetry";
import { buildDashboardApiUrl, env } from "./env";

type DashboardBootstrap = {
  telemetry: LightTelemetry;
  vehicleStatus: VehicleStatus;
  diagnosis: DiagnosisPayload | null;
  errors: string[];
};

export const fetchDashboardBootstrap = async (): Promise<DashboardBootstrap> => {
  return {
    telemetry: { speed: 0, rpm: 820, gear: "P" },
    vehicleStatus: "NORMAL",
    diagnosis: null,
    errors: [],
  };
};

export const requestManualDiagnosis = async (): Promise<void> => {
  const response = await fetch(buildDashboardApiUrl("/diagnosis/request"), {
    method: "POST",
    headers: {
      "Content-Type": "application/json",
    },
    body: JSON.stringify({
      vehicleId: env.vehicleId,
      requestedBy: "dashboard",
      reason: "manual-check",
    }),
  });

  if (!response.ok) {
    throw new Error(`${response.status} ${response.statusText}`);
  }
};

import type { Gear, LightTelemetry } from "../types/telemetry";

const gears: Gear[] = ["D", "D", "D", "D", "N", "D", "D", "R", "P"];

export const createMockTelemetryStream = (
  onUpdate: (telemetry: LightTelemetry) => void,
): (() => void) => {
  let tick = 0;

  const emit = () => {
    tick += 1;
    const speedBase = 42 + Math.sin(tick / 2.6) * 14;
    const speed = Math.max(0, Math.round(speedBase + (tick % 3) * 2));
    const rpm = Math.max(750, Math.round(1180 + speed * 26 + Math.sin(tick / 1.7) * 180));
    const gear = gears[tick % gears.length];

    onUpdate({ speed, rpm, gear });
  };

  emit();
  const timer = window.setInterval(emit, 1000);

  return () => window.clearInterval(timer);
};

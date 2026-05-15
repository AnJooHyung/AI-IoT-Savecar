import { describe, expect, it } from "vitest";
import { buildDashboardApiUrl, buildWebSocketUrl } from "./env";

describe("env helpers", () => {
  it("builds the manual diagnosis request url", () => {
    expect(buildDashboardApiUrl("/diagnosis/request")).toBe(
      "http://localhost:8080/api/dashboard/diagnosis/request",
    );
  });

  it("converts the configured ws base path into the real dashboard endpoint", () => {
    expect(buildWebSocketUrl()).toBe("ws://localhost:8080/ws/dashboard");
  });
});

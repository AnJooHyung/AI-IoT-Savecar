import type { DiagnosisRecordDetail } from "../types/diagnosis";

export const mockAutoDiagnosis: DiagnosisRecordDetail = {
  diagnosisId: "diag-cooling-001",
  detectedAt: "2026-05-18T10:30:00+09:00",
  reviewed: false,
  status: "WATCH",
  triggerType: "AUTO",
  title: "냉각계통 이상",
  anomalyProbability: 72,
  message: "점진적 이상 징후가 감지되었습니다.",
  evidence: [
    {
      id: "coolant-temp",
      label: "냉각수 온도 상승",
      value: "103°C",
      normalRange: "88°C ~ 96°C",
      reason: "주행 부하 대비 냉각수 온도가 완만하게 상승하는 패턴이 반복되었습니다.",
    },
    {
      id: "rpm-fluctuation",
      label: "RPM 변동 증가",
      value: "±420 rpm",
      normalRange: "±180 rpm 이내",
      reason: "저속 구간에서 팬 개입 시점과 함께 회전수 진동 폭이 커졌습니다.",
    },
    {
      id: "fan-noise",
      label: "팬 계통 소음",
      value: "비정상 진동 감지",
      reason: "팬 계통의 공진성 소음 패턴이 이전 주행 로그 대비 높게 나타났습니다.",
    },
  ],
  causes: [
    { id: "fan-motor", name: "냉각팬 모터 이상", probability: 66 },
    { id: "coolant-flow", name: "냉각수 순환 저하", probability: 23 },
    { id: "temp-sensor", name: "온도 센서 오차", probability: 11 },
  ],
  checklist: [
    { id: "q1", question: "정차 중에도 팬 소음이 평소보다 크게 들리나요?" },
    { id: "q2", question: "엔진룸 근처에서 달콤한 냄새가 느껴지나요?" },
    { id: "q3", question: "계기판 온도 표시가 평소보다 높게 유지되나요?" },
    { id: "q4", question: "에어컨을 켰을 때 더운 바람이 나오나요?" },
    { id: "q5", question: "차량 하부에 액체가 떨어진 흔적이 있나요?" },
  ],
  solution: {
    primaryCause: "냉각팬 모터 이상",
    probability: 72,
    drivingAdvice: "단거리 주행은 가능하지만 장시간 정체 구간은 피하는 것을 권장합니다.",
    maintenanceAdvice: "냉각팬 작동 여부와 냉각수 누수 여부를 우선 점검하세요.",
    recommendedInspection: "2주 내 냉각계통 점검 권장",
    estimatedCost: "150,000원 ~ 300,000원",
    evidenceTags: ["냉각수 온도", "RPM 불규칙", "팬 소음", "자가점검 응답"],
  },
};

export const createMockManualDiagnosis = (
  jobId: string,
  status: "NORMAL" | "WATCH",
): DiagnosisRecordDetail => ({
  ...mockAutoDiagnosis,
  diagnosisId:
    status === "WATCH" ? `diag-manual-watch-${jobId}` : `diag-manual-normal-${jobId}`,
  detectedAt: new Date().toISOString(),
  reviewed: status === "NORMAL",
  status,
  triggerType: "MANUAL",
  jobId,
  title: status === "WATCH" ? "냉각계통 정밀 점검 필요" : "차량 상태 정상",
  anomalyProbability: status === "WATCH" ? 76 : 12,
  message:
    status === "WATCH"
      ? "사용자 요청 점검과 최근 ECU 패턴을 종합한 결과 이상 가능성이 유지되었습니다."
      : "최근 10초 ECU 데이터와 사용자 요청 기반 재점검 결과 특이 이상이 확인되지 않았습니다.",
  solution:
    status === "WATCH"
      ? mockAutoDiagnosis.solution
      : {
          primaryCause: "즉시 점검 필요 징후 없음",
          probability: 12,
          drivingAdvice: "현재 상태에서는 평소처럼 주행해도 무방합니다.",
          maintenanceAdvice: "동일 증상이 반복되면 다시 상태진단을 요청해 주세요.",
          recommendedInspection: "정기 점검 주기 내 확인 권장",
          estimatedCost: "즉시 조치 필요 없음",
          evidenceTags: ["수동 점검", "최근 10초 ECU", "이상 징후 미감지"],
        },
});

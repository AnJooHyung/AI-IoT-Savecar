import type { DiagnosisPayload } from "../types/diagnosis";

export const mockDiagnosis: DiagnosisPayload = {
  status: "WATCH",
  title: "냉각계통 이상",
  anomalyProbability: 68,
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

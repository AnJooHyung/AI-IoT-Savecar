import {
  column,
  panel,
  row,
  shape,
  text,
  stroke,
} from "@oai/artifact-tool";

const COLORS = {
  pink: "#ff4f7b",
  pinkSoft: "#fff5f8",
  pinkLine: "#ffb4c5",
  pinkPale: "#ffe7ee",
  gray900: "#222222",
  gray700: "#555555",
  gray500: "#7a7a7a",
  white: "#ffffff",
};

function t(value, style, width = "fill") {
  return text(value, { width, style });
}

function bullet(items, size = 17, color = COLORS.gray900) {
  return column(
    { width: "fill", gap: 6 },
    items.map((item) =>
      t(`• ${item}`, `font: ${size}px Malgun Gothic; color:${color}; leading: 1.35;`)
    )
  );
}

function pill(label, fill = COLORS.pink, color = COLORS.white, width = 78) {
  return panel(
    {
      width,
      padding: { top: 7, right: 14, bottom: 7, left: 14 },
      fill,
      borderRadius: 999,
      align: "center",
      justify: "center",
    },
    t(label, `font: 17px Malgun Gothic; weight: 700; color:${color}; align:center;`, "hug")
  );
}

function roleChip(title, note) {
  return panel(
    {
      width: "fill",
      padding: 8,
      fill: COLORS.pinkSoft,
      line: stroke(`1 ${COLORS.pinkLine}`),
      borderRadius: 18,
    },
    column(
      { width: "fill", gap: 5 },
      [
        t(title, `font: 16px Malgun Gothic; weight: 700; color:${COLORS.pink};`),
        t(note, `font: 11px Malgun Gothic; color:${COLORS.gray700}; leading:1.2;`),
      ]
    )
  );
}

function sideCard(tag, title, bullets, note) {
  return panel(
    {
      width: 438,
      height: 318,
      padding: 22,
      fill: COLORS.white,
      line: stroke(`1 ${COLORS.pinkLine}`),
      borderRadius: 24,
    },
    column(
      { width: "fill", height: "fill", gap: 12 },
      [
        row(
          { width: "fill", justify: "between", align: "center" },
          [
            pill(tag, COLORS.pink),
            shape({
              width: 18,
              height: 18,
              geometry: "ellipse",
              fill: COLORS.pinkPale,
              line: stroke(`1 ${COLORS.pinkLine}`),
            }),
          ]
        ),
        t(title, `font: 24px Malgun Gothic; weight: 700; color:${COLORS.pink}; leading:1.2;`),
        bullet(bullets, 13),
        panel(
          {
            width: "fill",
            padding: 10,
            fill: COLORS.pinkSoft,
            borderRadius: 18,
          },
          t(
            note,
            `font: 12px Malgun Gothic; color:${COLORS.gray700}; leading:1.25;`,
          )
        ),
      ]
    )
  );
}

function centerCard() {
  return panel(
    {
      width: 260,
      height: 344,
      padding: 18,
      fill: COLORS.white,
      line: stroke(`1 ${COLORS.pinkLine}`),
      borderRadius: 24,
      align: "center",
    },
    column(
      { width: "fill", height: "fill", align: "center", gap: 10 },
      [
        panel(
          {
            width: 84,
            height: 84,
            fill: COLORS.pink,
            borderRadius: 999,
            align: "center",
            justify: "center",
          },
          t("GPT\nAPI", `font: 20px Malgun Gothic; weight: 700; color:${COLORS.white}; align:center; leading:1.05;`, "hug")
        ),
        t(
          "자동·수동 공통 역할",
          `font: 17px Malgun Gothic; weight: 700; color:${COLORS.gray900}; align:center;`,
          "fill"
        ),
        column(
          { width: "fill", gap: 6 },
          [
            roleChip("설명 생성", "진단 메시지 변환"),
            roleChip("질문 생성", "후속 질문 구성"),
            roleChip("조치 안내", "행동 가이드 생성"),
          ]
        ),
      ]
    )
  );
}

function bottomSummary() {
    return row(
    { width: "fill", justify: "between", align: "end" },
    [
      panel(
        {
          width: 1140,
          padding: { top: 14, right: 24, bottom: 14, left: 24 },
          fill: COLORS.pinkSoft,
          borderRadius: 26,
        },
        t(
          "자동진단은 AI 분석 결과를 사람 중심 안내로 확장하고, 수동진단은 운전자의 체감 증상을 바탕으로 별도의 진단 보조 정보를 생성합니다.",
          `font: 16px Malgun Gothic; weight: 700; color:${COLORS.gray900}; align:center; leading:1.25;`
        )
      ),
      t("10", `font: 16px Malgun Gothic; color:${COLORS.gray500}; align:right;`, "hug"),
    ]
  );
}

export async function slide01(presentation) {
  const slide = presentation.slides.add();
  slide.background.fill = COLORS.white;

  slide.compose(
    column(
        {
          width: "fill",
          height: "fill",
          padding: { top: 18, right: 28, bottom: 14, left: 28 },
          gap: 14,
        },
      [
        column(
          { width: "fill", align: "center", gap: 6 },
          [
            t("08 LLM API 역할", `font: 15px Malgun Gothic; weight: 700; color:${COLORS.gray500}; align:center;`, "hug"),
            t(
              "LLM API는 자동진단과 수동진단에서 서로 다른 방식으로 활용됩니다",
              `font: 27px Malgun Gothic; weight: 700; color:${COLORS.pink}; align:center;`,
              "hug"
            ),
            t(
              "자동진단은 AI 분석 결과를 설명과 후속 질문으로 확장하고, 수동진단은 운전자의 체감 증상을 기반으로 별도의 진단 보조 결과를 생성합니다.",
              `font: 15px Malgun Gothic; color:${COLORS.gray900}; align:center; leading:1.35;`,
              910
            ),
          ]
        ),
        row(
          { width: "fill", justify: "center", align: "start", gap: 18 },
          [
            sideCard(
              "AUTO",
              "자동진단에서의 역할",
              [
                "AI 모델이 추출한 이상 feature와 시나리오 후보를 입력으로 사용",
                "WATCH 상태에서 운전자용 진단 설명 생성",
                "상세진단에 사용할 확인 질문 생성",
                "최종 점검 순서와 권장 조치 생성",
              ],
              "AI 결과를 해석하고, 후속 점검 흐름으로 자연스럽게 연결합니다."
            ),
            centerCard(),
            sideCard(
              "MANUAL",
              "수동진단에서의 역할",
              [
                "운전자가 입력한 텍스트 또는 음성 증상을 입력으로 사용",
                "센서 수치와 별도로 가능한 원인 후보 생성",
                "증상 기반 설명과 우선 확인 항목 생성",
                "정비소 방문 필요 여부와 행동 가이드 제공",
              ],
              "차량 수치만으로는 알기 어려운 체감 이상을 보조 진단합니다."
            ),
          ]
        ),
        bottomSummary(),
      ]
    )
  );

  return slide;
}

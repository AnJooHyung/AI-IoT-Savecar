import { AnimatePresence, motion, type Transition } from "framer-motion";
import { useEffect, useMemo, useState } from "react";
import { fetchDashboardBootstrap, requestManualDiagnosis } from "./api/dashboardApi";
import { env } from "./api/env";
import { initializeWebsocketClient, triggerMockDiagnosis } from "./api/websocketClient";
import { CheckCompleteScreen } from "./components/dashboard/CheckCompleteScreen";
import { MainDashboardScreen } from "./components/dashboard/MainDashboardScreen";
import { ResultGuideScreen } from "./components/dashboard/ResultGuideScreen";
import { SelfCheckScreen } from "./components/dashboard/SelfCheckScreen";
import { WatchAlertScreen } from "./components/dashboard/WatchAlertScreen";
import { HeaderBar } from "./components/layout/HeaderBar";
import { IviFrame } from "./components/layout/IviFrame";
import { useDashboardStore } from "./store/dashboardStore";

const screenMotion: {
  initial: { opacity: number; y: number };
  animate: { opacity: number; y: number };
  exit: { opacity: number; y: number };
  transition: Transition;
} = {
  initial: { opacity: 0, y: 18 },
  animate: { opacity: 1, y: 0 },
  exit: { opacity: 0, y: -16 },
  transition: { duration: 0.35, ease: "easeOut" },
};

function App() {
  const [notice, setNotice] = useState<string | null>(null);
  const {
    vehicleStatus,
    screen,
    telemetry,
    diagnosis,
    currentQuestionIndex,
    updateTelemetry,
    syncStatus,
    startSelfCheck,
    answerQuestion,
    showResult,
    dismissWatch,
  } = useDashboardStore();

  useEffect(() => {
    let cancelled = false;

    void fetchDashboardBootstrap()
      .then((bootstrap) => {
        if (cancelled) {
          return;
        }

        updateTelemetry(bootstrap.telemetry);
        syncStatus(bootstrap.vehicleStatus, bootstrap.diagnosis);

        if (bootstrap.errors.length > 0) {
          console.warn("Dashboard bootstrap completed with errors.", bootstrap.errors);
          setNotice("일부 API 연결에 실패했습니다. 콘솔 로그를 확인하세요.");
        }
      })
      .catch((error) => {
        if (cancelled) {
          return;
        }
        console.warn("Failed to load dashboard bootstrap.", error);
        setNotice("초기 차량 상태 API 연결에 실패했습니다.");
      });

    const cleanup = initializeWebsocketClient({
      onTelemetry: updateTelemetry,
      onStatus: syncStatus,
    });

    return () => {
      cancelled = true;
      cleanup();
    };
  }, [syncStatus, updateTelemetry]);

  useEffect(() => {
    if (!notice) {
      return undefined;
    }

    const timer = window.setTimeout(() => setNotice(null), 2200);
    return () => window.clearTimeout(timer);
  }, [notice]);

  const content = useMemo(() => {
    if (!diagnosis && screen !== "MAIN_DASHBOARD") {
      return null;
    }

    switch (screen) {
      case "WATCH_ALERT":
        return diagnosis ? (
          <WatchAlertScreen
            telemetry={telemetry}
            diagnosis={diagnosis}
            onDismiss={dismissWatch}
            onProceed={startSelfCheck}
          />
        ) : null;
      case "AI_SELF_CHECK":
        return diagnosis ? (
          <SelfCheckScreen
            diagnosis={diagnosis}
            currentQuestionIndex={currentQuestionIndex}
            onAnswer={answerQuestion}
          />
        ) : null;
      case "CHECK_COMPLETE":
        return diagnosis ? <CheckCompleteScreen diagnosis={diagnosis} onShowResult={showResult} /> : null;
      case "RESULT_GUIDE":
        return diagnosis ? (
          <ResultGuideScreen
            diagnosis={diagnosis}
            onSave={() => setNotice("진단 저장 기능은 준비 중입니다.")}
            onReserve={() => setNotice("정비 예약 기능은 준비 중입니다.")}
          />
        ) : null;
      case "MAIN_DASHBOARD":
      default:
        return (
          <MainDashboardScreen
            telemetry={telemetry}
            vehicleStatus={vehicleStatus}
            diagnosis={diagnosis}
            onCheckStatus={() => {
              if (import.meta.env.VITE_USE_MOCK === "true") {
                triggerMockDiagnosis();
                return;
              }
              void requestManualDiagnosis()
                .then(() => {
                  setNotice(`진단 요청을 전송했습니다. (${env.vehicleId})`);
                })
                .catch((error) => {
                  console.warn("Failed to request manual diagnosis.", error);
                  setNotice("진단 요청 API 연결에 실패했습니다.");
                });
            }}
            onOpenHistory={() => setNotice("전체 내역 기능은 준비 중입니다.")}
          />
        );
    }
  }, [
    answerQuestion,
    currentQuestionIndex,
    diagnosis,
    dismissWatch,
    screen,
    showResult,
    startSelfCheck,
    telemetry,
    vehicleStatus,
  ]);

  return (
    <main className="relative flex min-h-screen items-center justify-center overflow-hidden bg-[#050608] px-8 py-10 text-white">
      <div className="pointer-events-none absolute inset-0 -z-10 bg-[radial-gradient(circle_at_top,rgba(215,168,94,0.16),transparent_26%),radial-gradient(circle_at_80%_20%,rgba(134,214,195,0.08),transparent_24%),linear-gradient(180deg,#030406,#08090c)]" />
      <IviFrame>
        <HeaderBar status={vehicleStatus} />
        <div className="relative flex-1 overflow-hidden">
          <AnimatePresence mode="wait">
            <motion.div key={screen} {...screenMotion} className="h-full">
              {content}
            </motion.div>
          </AnimatePresence>
          <AnimatePresence>
            {notice ? (
              <motion.div
                initial={{ opacity: 0, y: 16 }}
                animate={{ opacity: 1, y: 0 }}
                exit={{ opacity: 0, y: 16 }}
                className="absolute bottom-4 right-4 rounded-2xl border border-white/10 bg-black/40 px-4 py-3 text-sm text-zinc-200 backdrop-blur-xl"
              >
                {notice}
              </motion.div>
            ) : null}
          </AnimatePresence>
        </div>
      </IviFrame>
    </main>
  );
}

export default App;

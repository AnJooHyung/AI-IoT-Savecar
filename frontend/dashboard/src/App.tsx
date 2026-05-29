import { AnimatePresence, motion, type Transition } from 'framer-motion';
import { useEffect, useMemo, useRef, useState } from 'react';
import {
  answerDetailedDiagnosisQuestion,
  ensureDetailedDiagnosisSession,
  fetchDiagnosisDetail,
  fetchDiagnosisHistory,
  fetchPendingDiagnosisCount,
  markDiagnosisReviewed,
  startManualDiagnosis,
<<<<<<< HEAD
  syncDiagnosisRecord,
} from "./api/diagnosisClient";
import { initializeWebsocketClient } from "./api/websocketClient";
import { ConnectionErrorPanel } from "./components/common/ConnectionErrorPanel";
import { CheckCompleteScreen } from "./components/dashboard/CheckCompleteScreen";
import { DiagnosisHistoryScreen } from "./components/dashboard/DiagnosisHistoryScreen";
import { MainDashboardScreen } from "./components/dashboard/MainDashboardScreen";
import { ResultGuideScreen } from "./components/dashboard/ResultGuideScreen";
import { SelfCheckScreen } from "./components/dashboard/SelfCheckScreen";
import { WatchAlertScreen } from "./components/dashboard/WatchAlertScreen";
import { HeaderBar } from "./components/layout/HeaderBar";
import { IviFrame } from "./components/layout/IviFrame";
import { useDashboardStore } from "./store/dashboardStore";
import type { ChecklistAnswer, DiagnosisRecordSummary } from "./types/diagnosis";
import type { ConnectionStatus } from "./types/telemetry";
=======
} from './api/diagnosisClient';
import { initializeWebsocketClient } from './api/websocketClient';
import { ConnectionErrorPanel } from './components/common/ConnectionErrorPanel';
import { LoadingOverlay } from './components/common/LoadingOverlay';
import { CheckCompleteScreen } from './components/dashboard/CheckCompleteScreen';
import { DiagnosisHistoryScreen } from './components/dashboard/DiagnosisHistoryScreen';
import { MainDashboardScreen } from './components/dashboard/MainDashboardScreen';
import { ResultGuideScreen } from './components/dashboard/ResultGuideScreen';
import { SelfCheckScreen } from './components/dashboard/SelfCheckScreen';
import { WatchAlertScreen } from './components/dashboard/WatchAlertScreen';
import { HeaderBar } from './components/layout/HeaderBar';
import { IviFrame } from './components/layout/IviFrame';
import { useDashboardStore } from './store/dashboardStore';
import type {
  ChecklistAnswer,
  DiagnosisRecordSummary,
} from './types/diagnosis';
import type { ConnectionStatus } from './types/telemetry';
>>>>>>> 49bf99d25c00e998b75cbb1ac18e73cf34c039d0

const screenMotion: {
  initial: { opacity: number; y: number };
  animate: { opacity: number; y: number };
  exit: { opacity: number; y: number };
  transition: Transition;
} = {
  initial: { opacity: 0, y: 18 },
  animate: { opacity: 1, y: 0 },
  exit: { opacity: 0, y: -16 },
  transition: { duration: 0.35, ease: 'easeOut' },
};

<<<<<<< HEAD
function App() {
  const [notice, setNotice] = useState<string | null>(null);
  const [connectionStatus, setConnectionStatus] =
    useState<ConnectionStatus>("connecting");
  const [connectionError, setConnectionError] = useState<string | null>(null);
  const [requestLoading, setRequestLoading] = useState(false);
=======
const getErrorMessage = (error: unknown, fallback: string) =>
  error instanceof Error && error.message.trim().length > 0
    ? error.message
    : fallback;

function App() {
  const [notice, setNotice] = useState<string | null>(null);
  const [connectionStatus, setConnectionStatus] =
    useState<ConnectionStatus>('idle');
  const [globalLoading, setGlobalLoading] = useState<GlobalLoadingState | null>(
    {
      message: '서버 연결 준비 중입니다.',
    },
  );
  const [bootError, setBootError] = useState<BootErrorState | null>(null);
  const [retrySeed, setRetrySeed] = useState(0);
>>>>>>> 49bf99d25c00e998b75cbb1ac18e73cf34c039d0
  const {
    vehicleStatus,
    screen,
    telemetry,
    activeDiagnosis,
    pendingWatchDiagnosis,
    diagnosisHistory,
    selectedHistoryDiagnosisId,
    selectedHistoryDiagnosis,
    detailSessionId,
    pendingCount,
    currentQuestionIndex,
    historyLoading,
    manualDiagnosis,
    updateTelemetry,
    receiveDiagnosis,
    setDiagnosisHistory,
    setActiveDiagnosis,
    setSelectedHistoryDiagnosis,
    setSelectedHistoryDiagnosisId,
    setDetailSessionId,
    setPendingCount,
    setHistoryLoading,
    startManualDiagnosisRequest,
    markManualDiagnosisCollecting,
    completeManualDiagnosis,
    clearManualDiagnosis,
    openHistory,
    closeHistory,
    startSelfCheck,
    answerQuestion,
    showResult,
    dismissWatch,
    resetToMain,
    markDiagnosisReviewedLocally,
  } = useDashboardStore();
  const manualDiagnosisRef = useRef(manualDiagnosis);

  useEffect(() => {
    manualDiagnosisRef.current = manualDiagnosis;
  }, [manualDiagnosis]);

  const refreshPendingCount = async () => {
    const pending = await fetchPendingDiagnosisCount();
    setPendingCount(pending.count);
  };

  const reviewDiagnosisIfNeeded = async (
    diagnosisId: string,
    reviewed: boolean,
  ) => {
    if (reviewed) {
      return;
    }

    const nextDiagnosis = await markDiagnosisReviewed(diagnosisId);
    syncDiagnosisRecord(nextDiagnosis);
    markDiagnosisReviewedLocally(diagnosisId);
    await refreshPendingCount();
  };

<<<<<<< HEAD
  const prepareDetailedDiagnosisSession = async (diagnosisId: string) => {
    const session = await ensureDetailedDiagnosisSession(diagnosisId);
    setDetailSessionId(session.sessionId);

    const detail = await fetchDiagnosisDetail(diagnosisId);
    setSelectedHistoryDiagnosisId(diagnosisId);
    setSelectedHistoryDiagnosis(detail);
    setActiveDiagnosis(detail);
    startSelfCheck();
  };

  const handleDetailedDiagnosisAnswer = async (
    questionId: string,
    answer: ChecklistAnswer,
  ) => {
    const currentState = useDashboardStore.getState();
    const diagnosis = currentState.activeDiagnosis;
    if (!diagnosis) {
      return;
    }

    let sessionId = currentState.detailSessionId;
    if (!sessionId) {
      const session = await ensureDetailedDiagnosisSession(diagnosis.diagnosisId);
      sessionId = session.sessionId;
      setDetailSessionId(sessionId);
    }

    const answerPayload = await answerDetailedDiagnosisQuestion(
      diagnosis.diagnosisId,
      {
        sessionId,
        questionId,
        answer,
      },
    );
    setDetailSessionId(answerPayload.sessionId);

    const detail = await fetchDiagnosisDetail(diagnosis.diagnosisId);
    setActiveDiagnosis(detail);
    if (selectedHistoryDiagnosisId === diagnosis.diagnosisId) {
      setSelectedHistoryDiagnosis(detail);
    }

    answerQuestion(questionId, answer);

    if (answerPayload.reviewed) {
      markDiagnosisReviewedLocally(diagnosis.diagnosisId);
      await refreshPendingCount();
    }
  };

  const handleRequestManualDiagnosis = async () => {
    if (
      manualDiagnosis.status === "starting" ||
      manualDiagnosis.status === "collecting"
=======
  const handleRequestManualDiagnosis = async () => {
    if (
      manualDiagnosis.status === 'starting' ||
      manualDiagnosis.status === 'collecting'
>>>>>>> 49bf99d25c00e998b75cbb1ac18e73cf34c039d0
    ) {
      return;
    }

<<<<<<< HEAD
=======
    showLoading('진단 요청을 전송하는 중입니다.');
>>>>>>> 49bf99d25c00e998b75cbb1ac18e73cf34c039d0
    startManualDiagnosisRequest();
    setRequestLoading(true);

    try {
      const job = await startManualDiagnosis();
      markManualDiagnosisCollecting(job.jobId);
<<<<<<< HEAD
=======
      showLoading('진단 결과를 기다리는 중입니다.');
>>>>>>> 49bf99d25c00e998b75cbb1ac18e73cf34c039d0

      const currentState = useDashboardStore.getState();
      const preloadedDiagnosis =
        currentState.activeDiagnosis?.jobId === job.jobId
          ? currentState.activeDiagnosis
<<<<<<< HEAD
          : currentState.diagnosisHistory.find((item) => item.jobId === job.jobId) ??
            null;

      if (preloadedDiagnosis) {
        completeManualDiagnosis();
        if (preloadedDiagnosis.status === "NORMAL") {
          setNotice("수동 진단 결과 차량 상태는 정상입니다.");
=======
          : (currentState.diagnosisHistory.find(
              (item) => item.jobId === job.jobId,
            ) ?? null);

      if (preloadedDiagnosis) {
        completeManualDiagnosis();
        clearLoading();
        if (preloadedDiagnosis.status === 'NORMAL') {
          setNotice('수동 진단 결과 차량 상태는 정상입니다.');
>>>>>>> 49bf99d25c00e998b75cbb1ac18e73cf34c039d0
        }
        window.setTimeout(() => clearManualDiagnosis(), 0);
      }
    } catch (error) {
      clearManualDiagnosis();
<<<<<<< HEAD
      setNotice(
        error instanceof Error
          ? error.message
          : "수동 진단 요청을 시작하지 못했습니다.",
      );
    } finally {
      setRequestLoading(false);
=======
      clearLoading();
      setNotice(
        getErrorMessage(error, '수동 진단 요청을 시작하지 못했습니다.'),
      );
    }
  };

  const prepareDetailedDiagnosisSession = async (diagnosisId: string) => {
    const session = await ensureDetailedDiagnosisSession(diagnosisId);
    setDetailSessionId(session.sessionId);

    const detail = await fetchDiagnosisDetail(diagnosisId);
    setSelectedHistoryDiagnosisId(diagnosisId);
    setSelectedHistoryDiagnosis(detail);
    setActiveDiagnosis(detail);
    startSelfCheck();
  };

  const handleDetailedDiagnosisAnswer = async (
    questionId: string,
    answer: ChecklistAnswer,
  ) => {
    if (!activeDiagnosis) {
      return;
    }

    let sessionId = detailSessionId;
    if (!sessionId) {
      const session = await ensureDetailedDiagnosisSession(
        activeDiagnosis.diagnosisId,
      );
      sessionId = session.sessionId;
      setDetailSessionId(sessionId);
    }

    const response = await answerDetailedDiagnosisQuestion(
      activeDiagnosis.diagnosisId,
      {
        sessionId,
        questionId,
        answer,
      },
    );

    const detail = await fetchDiagnosisDetail(activeDiagnosis.diagnosisId);
    setActiveDiagnosis(detail);
    if (selectedHistoryDiagnosisId === detail.diagnosisId) {
      setSelectedHistoryDiagnosis(detail);
    }

    setDetailSessionId(response.sessionId);
    answerQuestion(questionId, answer);

    if (response.reviewed || detail.reviewed) {
      markDiagnosisReviewedLocally(detail.diagnosisId);
      await refreshPendingCount();
>>>>>>> 49bf99d25c00e998b75cbb1ac18e73cf34c039d0
    }
  };

  const openDiagnosisHistory = async () => {
    openHistory();
    setHistoryLoading(true);
<<<<<<< HEAD
=======
    showLoading('진단 이력을 불러오는 중입니다.');
>>>>>>> 49bf99d25c00e998b75cbb1ac18e73cf34c039d0

    try {
      const history = await fetchDiagnosisHistory();
      setDiagnosisHistory(history);

      if (history.length === 0) {
        setSelectedHistoryDiagnosisId(null);
        setSelectedHistoryDiagnosis(null);
        return;
      }

      const nextSelectedSummary =
        history.find(
          (item) =>
            item.diagnosisId === selectedHistoryDiagnosisId &&
            (item.reviewed || item.status !== 'WATCH'),
        ) ??
        history.find((item) => item.reviewed || item.status !== 'WATCH') ??
        null;

      if (!nextSelectedSummary) {
        setSelectedHistoryDiagnosisId(null);
        setSelectedHistoryDiagnosis(null);
        return;
      }

      const detail = await fetchDiagnosisDetail(
        nextSelectedSummary.diagnosisId,
      );
      setSelectedHistoryDiagnosisId(nextSelectedSummary.diagnosisId);
      setSelectedHistoryDiagnosis(detail);
      setDetailSessionId(null);
      await reviewDiagnosisIfNeeded(detail.diagnosisId, detail.reviewed);
    } catch {
      setNotice("진단 내역을 불러오지 못했습니다.");
      setSelectedHistoryDiagnosis(null);
<<<<<<< HEAD
=======
      setNotice(getErrorMessage(error, '진단 이력을 불러오지 못했습니다.'));
>>>>>>> 49bf99d25c00e998b75cbb1ac18e73cf34c039d0
    } finally {
      setHistoryLoading(false);
    }
  };

  const openHistoryDiagnosisDetail = async (item: DiagnosisRecordSummary) => {
    if (item.status === 'WATCH' && !item.reviewed && telemetry.gear !== 'P') {
      setNotice('주행을 멈추고 P 상태에서 다시 확인해 주세요.');
      return;
    }

<<<<<<< HEAD
    try {
      if (item.status === "WATCH" && !item.reviewed) {
=======
    showLoading('진단 상세 정보를 불러오는 중입니다.');

    try {
      if (item.status === 'WATCH' && !item.reviewed) {
>>>>>>> 49bf99d25c00e998b75cbb1ac18e73cf34c039d0
        await prepareDetailedDiagnosisSession(item.diagnosisId);
        return;
      }

      const detail = await fetchDiagnosisDetail(item.diagnosisId);
      setSelectedHistoryDiagnosisId(item.diagnosisId);
      setSelectedHistoryDiagnosis(detail);
      setDetailSessionId(null);
      await reviewDiagnosisIfNeeded(detail.diagnosisId, detail.reviewed);
<<<<<<< HEAD
    } catch {
      setNotice("진단 상세 정보를 불러오지 못했습니다.");
=======
    } catch (error) {
      setNotice(
        getErrorMessage(error, '진단 상세 정보를 불러오지 못했습니다.'),
      );
    } finally {
      clearLoading();
>>>>>>> 49bf99d25c00e998b75cbb1ac18e73cf34c039d0
    }
  };

  const handleProceedToSelfCheck = async () => {
    const watchDiagnosis =
      pendingWatchDiagnosis ??
      (activeDiagnosis?.status === 'WATCH' ? activeDiagnosis : null);

    if (!watchDiagnosis) {
      return;
    }

<<<<<<< HEAD
    if (telemetry.gear !== "P") {
      setNotice("상세 진단은 P 상태에서만 시작할 수 있습니다.");
      return;
    }

    await prepareDetailedDiagnosisSession(watchDiagnosis.diagnosisId);
=======
    showLoading('상세 점검 정보를 불러오는 중입니다.');

    try {
      await prepareDetailedDiagnosisSession(watchDiagnosis.diagnosisId);
    } catch (error) {
      setNotice(
        getErrorMessage(error, '상세 점검 정보를 불러오지 못했습니다.'),
      );
    } finally {
      clearLoading();
    }
>>>>>>> 49bf99d25c00e998b75cbb1ac18e73cf34c039d0
  };

  const handleShowResult = async () => {
    showResult();

    if (!activeDiagnosis) {
      return;
    }

    try {
      await reviewDiagnosisIfNeeded(
        activeDiagnosis.diagnosisId,
        activeDiagnosis.reviewed,
      );
<<<<<<< HEAD
    } catch {
      setNotice("진단 확인 상태를 갱신하지 못했습니다.");
=======
    } catch (error) {
      setNotice(
        getErrorMessage(error, '진단 확인 상태를 갱신하지 못했습니다.'),
      );
>>>>>>> 49bf99d25c00e998b75cbb1ac18e73cf34c039d0
    }
  };

  useEffect(() => {
    let active = true;

    refreshPendingCount().catch(() => {
      if (active) {
        setNotice("미점검 진단 건수를 불러오지 못했습니다.");
      }
    });

    const cleanup = initializeWebsocketClient({
      onTelemetry: updateTelemetry,
      onDiagnosis: async (diagnosis) => {
        const currentManualDiagnosis = manualDiagnosisRef.current;
        const isManualResult = diagnosis.triggerType === "MANUAL";
        const matchesCurrentManualJob =
          isManualResult &&
          currentManualDiagnosis.status === "collecting" &&
          diagnosis.jobId === currentManualDiagnosis.jobId;

        if (
          currentManualDiagnosis.suppressAutoResults &&
          diagnosis.triggerType === "AUTO"
        ) {
          return;
        }

<<<<<<< HEAD
        syncDiagnosisRecord(diagnosis);
        receiveDiagnosis(diagnosis);

        if (matchesCurrentManualJob) {
          completeManualDiagnosis();
        }

        try {
          if (active) {
            await refreshPendingCount();
=======
      setConnectionStatus('error');
      setBootError({
        title: '백엔드 연결 준비에 실패했습니다.',
        message,
      });
      clearLoading();
    };

    setBootError(null);
    setConnectionStatus('connecting');
    showLoading('서버 연결 준비 중입니다.');

    refreshPendingCount()
      .then(() => {
        bootPendingResolved = true;
        finishBootIfReady();
      })
      .catch((error) => {
        failBoot(
          getErrorMessage(error, '미확인 진단 건수를 불러오지 못했습니다.'),
        );
      });

    let cleanup: () => void = () => undefined;

    try {
      cleanup = initializeWebsocketClient({
        onTelemetry: updateTelemetry,
        onDiagnosis: async (diagnosis) => {
          const currentManualDiagnosis = manualDiagnosisRef.current;
          const isManualResult = diagnosis.triggerType === 'MANUAL';
          const matchesCurrentManualJob =
            isManualResult &&
            currentManualDiagnosis.status === 'collecting' &&
            diagnosis.jobId === currentManualDiagnosis.jobId;

          if (
            currentManualDiagnosis.suppressAutoResults &&
            diagnosis.triggerType === 'AUTO'
          ) {
            return;
>>>>>>> 49bf99d25c00e998b75cbb1ac18e73cf34c039d0
          }
        } catch {
          if (active) {
            setNotice("진단 상태를 동기화하지 못했습니다.");
          }
        }

<<<<<<< HEAD
        if (!active) {
          return;
        }
=======
          try {
            if (active) {
              await refreshPendingCount();
            }
          } catch (error) {
            if (active) {
              setNotice(
                getErrorMessage(error, '진단 상태를 동기화하지 못했습니다.'),
              );
            }
          }
>>>>>>> 49bf99d25c00e998b75cbb1ac18e73cf34c039d0

        if (matchesCurrentManualJob) {
          if (diagnosis.status === "NORMAL") {
            setNotice("수동 진단 결과 차량 상태는 정상입니다.");
          }
          window.setTimeout(() => clearManualDiagnosis(), 0);
        }
      },
      onConnectionStatusChange: (status) => {
        if (!active) {
          return;
        }

<<<<<<< HEAD
        setConnectionStatus(status);
        if (status === "connected") {
          setConnectionError(null);
        }
      },
      onError: (message) => {
        if (!active) {
          return;
        }
        setConnectionError(message);
      },
    });
=======
          if (matchesCurrentManualJob) {
            if (diagnosis.status === 'NORMAL') {
              setNotice('수동 진단 결과 차량 상태는 정상입니다.');
            }
            window.setTimeout(() => clearManualDiagnosis(), 0);
          }
        },
        onConnectionStatusChange: (status) => {
          if (!active) {
            return;
          }

          setConnectionStatus(status);

          if (status === 'connected') {
            bootSocketResolved = true;
            setBootError(null);
            finishBootIfReady();
            return;
          }

          if (status === 'error') {
            bootSocketResolved = true;
          }
        },
        onError: (message) => {
          if (!active) {
            return;
          }

          if (!bootPendingResolved || !bootSocketResolved) {
            failBoot(message);
            return;
          }

          setNotice(message);
        },
      });
    } catch (error) {
      failBoot(
        getErrorMessage(error, '실시간 진단 서버를 초기화하지 못했습니다.'),
      );
    }
>>>>>>> 49bf99d25c00e998b75cbb1ac18e73cf34c039d0

    return () => {
      active = false;
      cleanup();
    };
<<<<<<< HEAD
  }, [clearManualDiagnosis, completeManualDiagnosis, receiveDiagnosis, updateTelemetry]);
=======
  }, [
    clearManualDiagnosis,
    completeManualDiagnosis,
    receiveDiagnosis,
    retrySeed,
    updateTelemetry,
  ]);
>>>>>>> 49bf99d25c00e998b75cbb1ac18e73cf34c039d0

  useEffect(() => {
    if (manualDiagnosis.status !== 'collecting') {
      return undefined;
    }

    const timer = window.setTimeout(() => {
      clearManualDiagnosis();
<<<<<<< HEAD
      setNotice("수동 진단 결과 수신이 지연되고 있습니다. 잠시 후 다시 시도해 주세요.");
=======
      clearLoading();
      setNotice(
        '수동 진단 결과 수신이 지연되고 있습니다. 잠시 후 다시 시도해 주세요.',
      );
>>>>>>> 49bf99d25c00e998b75cbb1ac18e73cf34c039d0
    }, 16000);

    return () => window.clearTimeout(timer);
  }, [clearManualDiagnosis, manualDiagnosis.status]);

  useEffect(() => {
    if (!notice) {
      return undefined;
    }

    const timer = window.setTimeout(() => setNotice(null), 2200);
    return () => window.clearTimeout(timer);
  }, [notice]);

  const content = useMemo(() => {
    const watchAlertDiagnosis =
      pendingWatchDiagnosis ??
      (activeDiagnosis?.status === 'WATCH' ? activeDiagnosis : null);

    if (
      !activeDiagnosis &&
      !watchAlertDiagnosis &&
      screen !== 'MAIN_DASHBOARD' &&
      screen !== 'DIAGNOSIS_HISTORY'
    ) {
      return null;
    }

    switch (screen) {
      case 'DIAGNOSIS_HISTORY':
        return (
          <DiagnosisHistoryScreen
            history={diagnosisHistory}
            selectedDiagnosisId={selectedHistoryDiagnosisId}
            selectedDiagnosis={selectedHistoryDiagnosis}
            loading={historyLoading}
            onBack={closeHistory}
<<<<<<< HEAD
            onSelectDiagnosis={(item) => {
              void openHistoryDiagnosisDetail(item);
            }}
            onReserve={() => setNotice("정비 예약 기능은 준비 중입니다.")}
=======
            onSelectDiagnosis={openHistoryDiagnosisDetail}
            onReserve={() => setNotice('정비 예약 기능은 준비 중입니다.')}
>>>>>>> 49bf99d25c00e998b75cbb1ac18e73cf34c039d0
          />
        );
      case 'WATCH_ALERT':
        return watchAlertDiagnosis ? (
          <WatchAlertScreen
            telemetry={telemetry}
            status={vehicleStatus}
            diagnosis={watchAlertDiagnosis}
            onDismiss={dismissWatch}
            onProceed={() => {
<<<<<<< HEAD
              void handleProceedToSelfCheck().catch(() => {
                setNotice("상세 점검 정보를 불러오지 못했습니다.");
=======
              handleProceedToSelfCheck().catch(() => {
                clearLoading();
                setNotice('상세 점검 정보를 불러오지 못했습니다.');
>>>>>>> 49bf99d25c00e998b75cbb1ac18e73cf34c039d0
              });
            }}
          />
        ) : null;
      case 'AI_SELF_CHECK':
        return activeDiagnosis ? (
          <SelfCheckScreen
            diagnosis={activeDiagnosis}
            currentQuestionIndex={currentQuestionIndex}
            onAnswer={(questionId, answer) => {
<<<<<<< HEAD
              void handleDetailedDiagnosisAnswer(questionId, answer).catch(() => {
                setNotice("질문 답변을 반영하지 못했습니다.");
              });
=======
              handleDetailedDiagnosisAnswer(questionId, answer).catch(
                (error) => {
                  setNotice(
                    getErrorMessage(error, '답변을 처리하지 못했습니다.'),
                  );
                },
              );
>>>>>>> 49bf99d25c00e998b75cbb1ac18e73cf34c039d0
            }}
          />
        ) : null;
      case 'CHECK_COMPLETE':
        return activeDiagnosis ? (
          <CheckCompleteScreen
            diagnosis={activeDiagnosis}
<<<<<<< HEAD
            onShowResult={() => {
              void handleShowResult();
            }}
=======
            onShowResult={handleShowResult}
>>>>>>> 49bf99d25c00e998b75cbb1ac18e73cf34c039d0
          />
        ) : null;
      case 'RESULT_GUIDE':
        return activeDiagnosis ? (
          <ResultGuideScreen
            diagnosis={activeDiagnosis}
            primaryActionLabel="대시보드로"
            onPrimaryAction={resetToMain}
            secondaryActionLabel="정비 예약"
            onSecondaryAction={() =>
              setNotice('정비 예약 기능은 준비 중입니다.')
            }
          />
        ) : null;
      case 'MAIN_DASHBOARD':
      default: {
        const latestPendingDiagnosis =
          diagnosisHistory.find((item) => !item.reviewed) ??
          (activeDiagnosis && !activeDiagnosis.reviewed
            ? {
                diagnosisId: activeDiagnosis.diagnosisId,
                detectedAt: activeDiagnosis.detectedAt,
                reviewed: activeDiagnosis.reviewed,
                status: activeDiagnosis.status,
                triggerType: activeDiagnosis.triggerType,
                jobId: activeDiagnosis.jobId,
                title: activeDiagnosis.title,
                anomalyProbability: activeDiagnosis.anomalyProbability,
                message: activeDiagnosis.message,
                evidence: activeDiagnosis.evidence,
                causes: activeDiagnosis.causes,
                checklist: activeDiagnosis.checklist,
                solution: activeDiagnosis.solution,
              }
            : null);

        return (
          <MainDashboardScreen
            telemetry={telemetry}
            vehicleStatus={vehicleStatus}
            diagnosis={latestPendingDiagnosis}
            pendingCount={pendingCount}
            manualDiagnosis={manualDiagnosis}
<<<<<<< HEAD
            requestLoading={requestLoading}
            onRequestDiagnosis={() => {
              void handleRequestManualDiagnosis();
            }}
            onOpenHistory={() => {
              void openDiagnosisHistory();
=======
            requestLoading={manualDiagnosis.status === 'starting'}
            onRequestDiagnosis={() => {
              handleRequestManualDiagnosis().catch(() => {
                clearLoading();
                setNotice('수동 진단 요청을 처리하지 못했습니다.');
              });
            }}
            onOpenHistory={() => {
              openDiagnosisHistory().catch(() => {
                clearLoading();
                setNotice('진단 이력을 불러오지 못했습니다.');
              });
>>>>>>> 49bf99d25c00e998b75cbb1ac18e73cf34c039d0
            }}
          />
        );
      }
    }
  }, [
    activeDiagnosis,
    closeHistory,
    currentQuestionIndex,
    diagnosisHistory,
    dismissWatch,
    historyLoading,
    manualDiagnosis,
    pendingCount,
    pendingWatchDiagnosis,
    requestLoading,
    resetToMain,
    screen,
    selectedHistoryDiagnosis,
    selectedHistoryDiagnosisId,
    telemetry,
    vehicleStatus,
  ]);

  return (
    <main className="relative flex min-h-screen items-center justify-center overflow-hidden bg-[#050608] px-8 py-10 text-white">
      <div className="pointer-events-none absolute inset-0 -z-10 bg-[radial-gradient(circle_at_top,rgba(215,168,94,0.16),transparent_26%),radial-gradient(circle_at_80%_20%,rgba(134,214,195,0.08),transparent_24%),linear-gradient(180deg,#030406,#08090c)]" />
      <IviFrame>
        <HeaderBar status={vehicleStatus} connectionStatus={connectionStatus} />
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
          {connectionError ? (
            <ConnectionErrorPanel
              title="실시간 연결 오류"
              message={connectionError}
              onRetry={() => window.location.reload()}
            />
          ) : null}
        </div>
      </IviFrame>
    </main>
  );
}

export default App;

package com.savecar.backend.diagnosis;

import com.savecar.backend.common.DiagnosisTriggerType;
import com.savecar.backend.common.VehicleStatus;
import com.savecar.backend.diagnosis.client.DiagnosisClient;
import com.savecar.backend.diagnosis.detail.DetailedDiagnosisScoreCalculator;
import com.savecar.backend.diagnosis.detail.DiagnosisContextService;
import com.savecar.backend.diagnosis.dto.CauseCandidate;
import com.savecar.backend.diagnosis.dto.DiagnosisEvaluation;
import com.savecar.backend.diagnosis.dto.DiagnosisResult;
import com.savecar.backend.history.DiagnosisHistoryService;
import com.savecar.backend.simulator.client.SimulatorClient;
import com.savecar.backend.simulator.dto.EcuWindowControlSnapshot;
import com.savecar.backend.simulator.dto.EcuWindowDerivedSignals;
import com.savecar.backend.simulator.dto.EcuWindowRawSignals;
import com.savecar.backend.simulator.dto.EcuWindowRequest;
import com.savecar.backend.simulator.dto.EcuWindowSample;
import com.savecar.backend.simulator.dto.ManualDiagnosisRequest;
import com.savecar.backend.simulator.dto.SimulatorDiagnosisWindow;
import com.savecar.backend.simulator.dto.SimulatorDrivingState;
import com.savecar.backend.simulator.dto.SimulatorLatestControl;
import com.savecar.backend.telemetry.dto.LightTelemetryMessage;
import com.savecar.backend.websocket.DashboardCompatibilityMapper;
import com.savecar.backend.websocket.DashboardCompatibilityMessage;
import com.savecar.backend.websocket.DashboardDiagnosisMapper;
import com.savecar.backend.websocket.DashboardDiagnosisMessage;
import com.savecar.backend.websocket.DashboardPushService;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.Executor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.scheduling.TaskScheduler;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DefaultDiagnosisOrchestrationServiceTest {

    @Mock
    private DiagnosisClient diagnosisClient;
    @Mock
    private DashboardPushService dashboardPushService;
    @Mock
    private SimulatorSnapshotMapper simulatorSnapshotMapper;
    @Mock
    private DashboardDiagnosisMapper dashboardDiagnosisMapper;
    @Mock
    private DashboardCompatibilityMapper dashboardCompatibilityMapper;
    @Mock
    private SimulatorClient simulatorClient;
    @Mock
    private DiagnosisHistoryService diagnosisHistoryService;
    @Mock
    private DiagnosisContextService diagnosisContextService;
    @Mock
    private TaskScheduler taskScheduler;

    private final Executor directExecutor = Runnable::run;
    private final DetailedDiagnosisScoreCalculator detailedDiagnosisScoreCalculator = new DetailedDiagnosisScoreCalculator();

    @Test
    void handlesTrackBAutoDiagnosisThroughDiagnosisClient() {
        DefaultDiagnosisOrchestrationService service = newService();
        EcuWindowRequest request = buildWindow("DIESEL-001", "EXHAUST_CATALYST_OVERHEAT", "2026-05-20T12:00:00Z");

        when(diagnosisClient.evaluateDiagnosis(any())).thenReturn(evaluation(watchResult("DIESEL-001", "exhaust-catalyst-overheat", "배기/촉매 과열")));
        when(dashboardDiagnosisMapper.toDashboardDiagnosisMessage(any(), any(), any()))
                .thenReturn(message("diag-auto", DiagnosisTriggerType.AUTO, null, "배기/촉매 과열", VehicleStatus.WATCH));
        when(dashboardCompatibilityMapper.toCompatibilityMessage(any(), any(), any()))
                .thenReturn(new DashboardCompatibilityMessage(null, null, null));
        when(diagnosisHistoryService.save(eq("DIESEL-001"), any()))
                .thenAnswer(invocation -> invocation.getArgument(1));

        service.handleEcuWindowRequest(request);

        verify(diagnosisClient).evaluateDiagnosis(any());
        verify(dashboardPushService).pushLightTelemetry(any(LightTelemetryMessage.class));
        verify(dashboardPushService).pushDiagnosis(any(DashboardDiagnosisMessage.class));
        verify(diagnosisContextService).save(any());
    }

    @Test
    void publishesNormalWithoutExtraGuidanceWhenDiagnosisClientReturnsNormal() {
        DefaultDiagnosisOrchestrationService service = newService();
        EcuWindowRequest request = buildWindow("DIESEL-001", "NORMAL", "2026-05-20T12:00:00Z");

        when(diagnosisClient.evaluateDiagnosis(any())).thenReturn(evaluation(normalResult("DIESEL-001")));
        when(dashboardDiagnosisMapper.toDashboardDiagnosisMessage(any(), any(), any()))
                .thenReturn(message("diag-normal", DiagnosisTriggerType.AUTO, null, "정상 주행 상태", VehicleStatus.NORMAL));
        when(dashboardCompatibilityMapper.toCompatibilityMessage(any(), any(), any()))
                .thenReturn(new DashboardCompatibilityMessage(null, null, null));
        when(diagnosisHistoryService.save(eq("DIESEL-001"), any()))
                .thenAnswer(invocation -> invocation.getArgument(1));

        service.handleEcuWindowRequest(request);

        verify(diagnosisClient).evaluateDiagnosis(any());
        verify(dashboardPushService).pushDiagnosis(any(DashboardDiagnosisMessage.class));
        verify(diagnosisContextService).save(any());
    }

    @Test
    void ignoresNullAiFeatureEntriesWhenStoringDiagnosisContext() {
        DefaultDiagnosisOrchestrationService service = newService();
        EcuWindowRequest request = buildWindowWithNullableAiFeatures("DIESEL-001", "COOLING_DEGRADATION", "2026-05-20T12:00:00Z");

        when(diagnosisClient.evaluateDiagnosis(any())).thenReturn(evaluation(watchResult("DIESEL-001", "cooling-degradation", "냉각 성능 저하")));
        when(dashboardDiagnosisMapper.toDashboardDiagnosisMessage(any(), any(), any()))
                .thenReturn(message("diag-null-features", DiagnosisTriggerType.AUTO, null, "냉각 성능 저하", VehicleStatus.WATCH));
        when(dashboardCompatibilityMapper.toCompatibilityMessage(any(), any(), any()))
                .thenReturn(new DashboardCompatibilityMessage(null, null, null));
        when(diagnosisHistoryService.save(eq("DIESEL-001"), any()))
                .thenAnswer(invocation -> invocation.getArgument(1));

        assertDoesNotThrow(() -> service.handleEcuWindowRequest(request));

        verify(dashboardPushService).pushDiagnosis(any(DashboardDiagnosisMessage.class));
        verify(diagnosisContextService).save(any());
    }

    @Test
    void startsManualDiagnosisInParkUsingPinnedWindowWithoutGpt() {
        DefaultDiagnosisOrchestrationService service = newService();
        ArgumentCaptor<Runnable> runnableCaptor = ArgumentCaptor.forClass(Runnable.class);
        OffsetDateTime recentStart = OffsetDateTime.now().minusSeconds(10);

        when(simulatorClient.getLatestControl()).thenReturn(Optional.of(
                new SimulatorLatestControl("DIESEL-001", "P", "EXHAUST_CATALYST_OVERHEAT", "SMELL_BURNING", "배기/촉매 과열", true, 0, 100)
        ));
        when(simulatorClient.getLatestDiagnosisWindow()).thenReturn(Optional.of(
                new SimulatorDiagnosisWindow(
                        true,
                        buildWindow("DIESEL-001", "EXHAUST_CATALYST_OVERHEAT", recentStart.toString()),
                        recentStart.plusSeconds(10),
                        "D"
                )
        ));
        when(taskScheduler.schedule(runnableCaptor.capture(), any(Instant.class))).thenReturn(null);
        when(simulatorClient.getDrivingState()).thenReturn(Optional.of(new SimulatorDrivingState(18420.7, 0, 850, "P")));
        when(diagnosisClient.evaluateDiagnosis(any())).thenReturn(evaluation(watchResult("DIESEL-001", "exhaust-catalyst-overheat", "배기/촉매 과열")));
        when(dashboardDiagnosisMapper.toDashboardDiagnosisMessage(any(), any(), any()))
                .thenReturn(message("diag-manual", DiagnosisTriggerType.MANUAL, "job-1", "배기/촉매 과열", VehicleStatus.WATCH));
        when(dashboardCompatibilityMapper.toCompatibilityMessage(any(), any(), any()))
                .thenReturn(new DashboardCompatibilityMessage(null, null, null));
        when(diagnosisHistoryService.save(eq("DIESEL-001"), any()))
                .thenAnswer(invocation -> invocation.getArgument(1));

        String jobId = service.handleManualDiagnosisRequest(new ManualDiagnosisRequest("DIESEL-001", "dashboard", "manual-start"));

        assertNotNull(jobId);
        runnableCaptor.getValue().run();

        verify(diagnosisClient).evaluateDiagnosis(any());
        verify(dashboardPushService).pushDiagnosis(any(DashboardDiagnosisMessage.class));
        verify(diagnosisContextService).save(any());
    }

    @Test
    void doesNotCallDetailedGptForManualDiagnosisWhileDriving() {
        DefaultDiagnosisOrchestrationService service = newService();
        ArgumentCaptor<Runnable> runnableCaptor = ArgumentCaptor.forClass(Runnable.class);
        OffsetDateTime freshStart = OffsetDateTime.now().minusSeconds(5);

        when(simulatorClient.getLatestControl()).thenReturn(Optional.of(
                new SimulatorLatestControl("DIESEL-001", "D", "COOLING_DEGRADATION", "SMELL_BURNING", "냉각 성능 저하", true, 25, 0)
        ));
        when(taskScheduler.schedule(runnableCaptor.capture(), any(Instant.class))).thenReturn(null);
        when(simulatorClient.getLatestDiagnosisWindow()).thenReturn(Optional.of(
                new SimulatorDiagnosisWindow(
                        true,
                        buildWindow("DIESEL-001", "COOLING_DEGRADATION", freshStart.toString()),
                        freshStart.plusSeconds(10),
                        "D"
                )
        ));
        when(simulatorClient.getDrivingState()).thenReturn(Optional.of(new SimulatorDrivingState(18420.7, 35, 1700, "D")));
        when(diagnosisClient.evaluateDiagnosis(any())).thenReturn(evaluation(watchResult("DIESEL-001", "cooling-degradation", "냉각 성능 저하")));
        when(dashboardDiagnosisMapper.toDashboardDiagnosisMessage(any(), any(), any()))
                .thenReturn(message("diag-manual-d", DiagnosisTriggerType.MANUAL, "job-2", "냉각 성능 저하", VehicleStatus.WATCH));
        when(dashboardCompatibilityMapper.toCompatibilityMessage(any(), any(), any()))
                .thenReturn(new DashboardCompatibilityMessage(null, null, null));
        when(diagnosisHistoryService.save(eq("DIESEL-001"), any()))
                .thenAnswer(invocation -> invocation.getArgument(1));

        service.handleManualDiagnosisRequest(new ManualDiagnosisRequest("DIESEL-001", "dashboard", "manual-start"));
        runnableCaptor.getValue().run();

        verify(diagnosisClient).evaluateDiagnosis(any());
        verify(dashboardPushService).pushDiagnosis(any(DashboardDiagnosisMessage.class));
        verify(diagnosisContextService).save(any());
    }

    @Test
    void rejectsManualDiagnosisInParkWhenPinnedWindowIsUnavailable() {
        DefaultDiagnosisOrchestrationService service = newService();

        when(simulatorClient.getLatestControl()).thenReturn(Optional.of(
                new SimulatorLatestControl("DIESEL-001", "P", "EXHAUST_CATALYST_OVERHEAT", "SMELL_BURNING", "배기/촉매 과열", true, 0, 100)
        ));
        when(simulatorClient.getLatestDiagnosisWindow()).thenReturn(Optional.empty());

        assertThrows(
                ManualDiagnosisStartRejectedException.class,
                () -> service.handleManualDiagnosisRequest(new ManualDiagnosisRequest("DIESEL-001", "dashboard", "manual-start"))
        );
    }

    @Test
    void doesNotPublishDriveGearManualDiagnosisWhenNoFreshWindowArrives() {
        DefaultDiagnosisOrchestrationService service = newService();
        ArgumentCaptor<Runnable> runnableCaptor = ArgumentCaptor.forClass(Runnable.class);

        when(simulatorClient.getLatestControl()).thenReturn(Optional.of(
                new SimulatorLatestControl("DIESEL-001", "D", "COOLING_DEGRADATION", "SMELL_BURNING", "냉각 성능 저하", true, 25, 0)
        ));
        when(taskScheduler.schedule(runnableCaptor.capture(), any(Instant.class))).thenReturn(null);
        when(simulatorClient.getLatestDiagnosisWindow()).thenReturn(Optional.of(
                new SimulatorDiagnosisWindow(
                        true,
                        buildWindow("DIESEL-001", "NORMAL", "2020-05-20T12:00:05Z"),
                        OffsetDateTime.parse("2020-05-20T12:00:15Z"),
                        "D"
                )
        ));

        service.handleManualDiagnosisRequest(new ManualDiagnosisRequest("DIESEL-001", "dashboard", "manual-start"));
        runnableCaptor.getValue().run();

        verify(diagnosisClient, never()).evaluateDiagnosis(any());
        verify(dashboardPushService, never()).pushDiagnosis(any(DashboardDiagnosisMessage.class));
        verify(diagnosisHistoryService, never()).save(eq("DIESEL-001"), any());
    }

    private DefaultDiagnosisOrchestrationService newService() {
        return new DefaultDiagnosisOrchestrationService(
                diagnosisClient,
                dashboardPushService,
                simulatorSnapshotMapper,
                dashboardDiagnosisMapper,
                dashboardCompatibilityMapper,
                simulatorClient,
                diagnosisHistoryService,
                diagnosisContextService,
                detailedDiagnosisScoreCalculator,
                taskScheduler,
                directExecutor,
                10,
                30
        );
    }

    private DiagnosisEvaluation evaluation(DiagnosisResult diagnosisResult) {
        return DiagnosisEvaluation.fromResult(diagnosisResult);
    }

    private DiagnosisResult watchResult(String vehicleId, String code, String label) {
        return new DiagnosisResult(
                vehicleId,
                Instant.parse("2026-05-20T12:00:10Z"),
                VehicleStatus.WATCH,
                0.82,
                0.18,
                List.of(new CauseCandidate(code, label, 0.82)),
                0.88,
                List.of()
        );
    }

    private DiagnosisResult normalResult(String vehicleId) {
        return new DiagnosisResult(
                vehicleId,
                Instant.parse("2026-05-20T12:00:10Z"),
                VehicleStatus.NORMAL,
                0.04,
                0.0,
                List.of(),
                0.97,
                List.of()
        );
    }

    private EcuWindowRequest buildWindow(String vehicleId, String scenarioTag, String startTime) {
        OffsetDateTime start = OffsetDateTime.parse(startTime);
        return new EcuWindowRequest(
                vehicleId,
                "window-" + start.toEpochSecond(),
                start,
                start.plusSeconds(9),
                1,
                scenarioTag,
                scenarioTag,
                List.of(),
                List.of(
                        sample(start, 2200.0, 48.0, 42.0, 96.0, 48.0, 7.2, 35.0, 84.0),
                        sample(start.plusSeconds(1), 2240.0, 49.0, 43.0, 97.0, 49.0, 7.4, 36.0, 85.0)
                )
        );
    }

    private EcuWindowRequest buildWindowWithNullableAiFeatures(String vehicleId, String scenarioTag, String startTime) {
        OffsetDateTime start = OffsetDateTime.parse(startTime);
        java.util.LinkedHashMap<String, Double> aiFeatures = new java.util.LinkedHashMap<>();
        aiFeatures.put("EngineCoolantTemperature(°C)", 108.0);
        aiFeatures.put("Voltage(OBDAdapter)(V)", null);
        aiFeatures.put("TimingAdvance(°)", 24.0);

        return new EcuWindowRequest(
                vehicleId,
                "window-null-" + start.toEpochSecond(),
                start,
                start.plusSeconds(9),
                1,
                scenarioTag,
                scenarioTag,
                List.of(),
                List.of(
                        new EcuWindowSample(
                                start,
                                new EcuWindowRawSignals(2200.0, 48.0, 42.0, 96.0, 48.0, 7.2, 35.0, 84.0),
                                new EcuWindowDerivedSignals(18.0, 7.1, 2.8, 3.9, 465.0, 11.2, 33.0),
                                aiFeatures,
                                new EcuWindowControlSnapshot("D", 45.0, 0.0)
                        )
                )
        );
    }

    private EcuWindowSample sample(
            OffsetDateTime time,
            double rpm,
            double speed,
            double load,
            double coolant,
            double intakeTemp,
            double fuel,
            double throttle,
            double manifold
    ) {
        return new EcuWindowSample(
                time,
                new EcuWindowRawSignals(rpm, speed, load, coolant, intakeTemp, fuel, throttle, manifold),
                new EcuWindowDerivedSignals(18.0, 7.1, 2.8, 3.9, 465.0, 11.2, 33.0),
                Map.of(),
                new EcuWindowControlSnapshot("D", 45.0, 0.0)
        );
    }

    private DashboardDiagnosisMessage message(
            String diagnosisId,
            DiagnosisTriggerType triggerType,
            String jobId,
            String title,
            VehicleStatus status
    ) {
        return new DashboardDiagnosisMessage(
                diagnosisId,
                Instant.parse("2026-05-20T12:00:10Z"),
                status == VehicleStatus.NORMAL,
                status,
                triggerType,
                jobId,
                title,
                status == VehicleStatus.WATCH ? 82 : 97,
                status == VehicleStatus.WATCH
                        ? "주의가 필요한 이상 징후가 감지되었습니다."
                        : "현재 수집된 기준값에서는 정상 범위입니다.",
                List.of(),
                List.of(),
                List.of(),
                null
        );
    }
}

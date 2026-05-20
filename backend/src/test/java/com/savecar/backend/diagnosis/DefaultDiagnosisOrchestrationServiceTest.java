package com.savecar.backend.diagnosis;

<<<<<<< ours
=======
import com.savecar.backend.common.DiagnosisTriggerType;
>>>>>>> theirs
import com.savecar.backend.common.VehicleStatus;
import com.savecar.backend.diagnosis.client.DiagnosisClient;
import com.savecar.backend.diagnosis.dto.AiDiagnosisRequest;
import com.savecar.backend.diagnosis.dto.DiagnosisResult;
import com.savecar.backend.gpt.GptEnrichmentService;
import com.savecar.backend.gpt.dto.WatchGuidance;
<<<<<<< ours
import com.savecar.backend.simulator.client.SimulatorClient;
import com.savecar.backend.websocket.DashboardDiagnosisMessage;
import com.savecar.backend.websocket.DashboardCompatibilityMessage;
import com.savecar.backend.websocket.DashboardCompatibilityMapper;
import com.savecar.backend.websocket.DashboardDiagnosisMapper;
import com.savecar.backend.telemetry.dto.LightTelemetryMessage;
=======
import com.savecar.backend.history.DiagnosisHistoryService;
import com.savecar.backend.simulator.client.SimulatorClient;
>>>>>>> theirs
import com.savecar.backend.simulator.dto.AirIntakeEcuSnapshot;
import com.savecar.backend.simulator.dto.EngineEcuSnapshot;
import com.savecar.backend.simulator.dto.ExhaustEcuSnapshot;
import com.savecar.backend.simulator.dto.LegacyEcuSignals;
import com.savecar.backend.simulator.dto.LegacyNodeSignals;
import com.savecar.backend.simulator.dto.LegacyTrackBRequest;
<<<<<<< ours
import com.savecar.backend.simulator.dto.SimulatorDrivingState;
import com.savecar.backend.simulator.dto.SimulatorEcuGroups;
import com.savecar.backend.simulator.dto.SimulatorSnapshotRequest;
import com.savecar.backend.simulator.dto.SimulatorSnapshotSample;
import com.savecar.backend.websocket.DashboardPushService;
=======
import com.savecar.backend.simulator.dto.ManualDiagnosisRequest;
import com.savecar.backend.simulator.dto.SimulatorDrivingState;
import com.savecar.backend.simulator.dto.SimulatorEcuGroups;
import com.savecar.backend.simulator.dto.SimulatorLatestControl;
import com.savecar.backend.simulator.dto.SimulatorSnapshotRequest;
import com.savecar.backend.simulator.dto.SimulatorSnapshotSample;
import com.savecar.backend.telemetry.dto.LightTelemetryMessage;
import com.savecar.backend.websocket.DashboardCompatibilityMapper;
import com.savecar.backend.websocket.DashboardCompatibilityMessage;
import com.savecar.backend.websocket.DashboardDiagnosisMapper;
import com.savecar.backend.websocket.DashboardDiagnosisMessage;
import com.savecar.backend.websocket.DashboardPushService;
import com.savecar.backend.websocket.DiagnosisMessageContext;
>>>>>>> theirs
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
<<<<<<< ours
import static org.mockito.Mockito.eq;
=======
>>>>>>> theirs

@ExtendWith(MockitoExtension.class)
class DefaultDiagnosisOrchestrationServiceTest {

    @Mock
    private DiagnosisClient diagnosisClient;

    @Mock
    private GptEnrichmentService gptEnrichmentService;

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

<<<<<<< ours
=======
    @Mock
    private DiagnosisHistoryService diagnosisHistoryService;

>>>>>>> theirs
    @InjectMocks
    private DefaultDiagnosisOrchestrationService diagnosisOrchestrationService;

    @Test
<<<<<<< ours
    void requestsDiagnosisAndPushesWhenSnapshotIsNormal() {
=======
    void requestsDiagnosisAndPublishesAutoResult() {
>>>>>>> theirs
        AiDiagnosisRequest aiRequest = new AiDiagnosisRequest(
                "DIESEL-001",
                OffsetDateTime.parse("2026-05-14T12:00:00Z"),
                "VIRTUAL_HPC",
                "NORMAL",
                false,
                10,
                1,
                List.of()
        );
        DiagnosisResult diagnosisResult = new DiagnosisResult(
                "DIESEL-001",
                Instant.parse("2026-05-14T12:00:00Z"),
                VehicleStatus.NORMAL,
                0.02,
                0.0,
                List.of(),
                0.98,
                List.of()
        );

        when(simulatorSnapshotMapper.toAiDiagnosisRequest(any())).thenReturn(aiRequest);
        when(diagnosisClient.requestDiagnosis(aiRequest)).thenReturn(diagnosisResult);
        when(gptEnrichmentService.enrichIfWatch(diagnosisResult, aiRequest)).thenReturn(Optional.empty());
<<<<<<< ours
        when(dashboardDiagnosisMapper.toDashboardDiagnosisMessage(diagnosisResult, Optional.empty()))
                .thenReturn(normalDashboardMessage());
        when(dashboardCompatibilityMapper.toCompatibilityMessage(any(), any(), any())).thenReturn(compatibilityMessage());

        diagnosisOrchestrationService.handleSimulatorSnapshot(sampleRequest(false, "NORMAL"));

        verify(diagnosisClient, times(1)).requestDiagnosis(aiRequest);
        verify(gptEnrichmentService, times(1)).enrichIfWatch(diagnosisResult, aiRequest);
        verify(dashboardDiagnosisMapper, times(1)).toDashboardDiagnosisMessage(diagnosisResult, Optional.empty());
        verify(dashboardPushService, times(1)).pushLightTelemetry(any());
        verify(dashboardPushService, times(1)).pushDiagnosis(any());
        verify(dashboardPushService, times(1)).pushDashboardCompatibility(any());
    }

    @Test
    void requestsDiagnosisAndPushesWhenSnapshotIsActive() {
        AiDiagnosisRequest aiRequest = new AiDiagnosisRequest(
                "DIESEL-001",
                OffsetDateTime.parse("2026-05-14T12:00:00Z"),
                "VIRTUAL_HPC",
                "SMELL_EXHAUST",
                true,
                10,
                1,
                List.of()
        );
        DiagnosisResult diagnosisResult = new DiagnosisResult(
                "DIESEL-001",
                Instant.parse("2026-05-14T12:00:00Z"),
                VehicleStatus.NORMAL,
                0.12,
                0.0,
                List.of(),
                0.92,
                List.of()
        );

        when(simulatorSnapshotMapper.toAiDiagnosisRequest(any())).thenReturn(aiRequest);
        when(diagnosisClient.requestDiagnosis(aiRequest)).thenReturn(diagnosisResult);
        when(gptEnrichmentService.enrichIfWatch(diagnosisResult, aiRequest)).thenReturn(Optional.empty());
        when(dashboardDiagnosisMapper.toDashboardDiagnosisMessage(diagnosisResult, Optional.empty()))
                .thenReturn(normalDashboardMessage());
        when(dashboardCompatibilityMapper.toCompatibilityMessage(any(), any(), any())).thenReturn(compatibilityMessage());

        diagnosisOrchestrationService.handleSimulatorSnapshot(sampleRequest(true, "SMELL_EXHAUST"));

        verify(diagnosisClient, times(1)).requestDiagnosis(aiRequest);
        verify(gptEnrichmentService, times(1)).enrichIfWatch(diagnosisResult, aiRequest);
        verify(dashboardDiagnosisMapper, times(1)).toDashboardDiagnosisMessage(diagnosisResult, Optional.empty());
        verify(dashboardPushService, times(1)).pushLightTelemetry(any());
        verify(dashboardPushService, times(1)).pushDiagnosis(any());
        verify(dashboardPushService, times(1)).pushDashboardCompatibility(any());
    }

    @Test
    void fallsBackToBackendDiagnosisWhenAiClientFails() {
        AiDiagnosisRequest aiRequest = new AiDiagnosisRequest(
                "DIESEL-001",
                OffsetDateTime.parse("2026-05-14T12:00:00Z"),
                "VIRTUAL_HPC",
                "SMELL_EXHAUST",
                true,
                10,
                1,
                List.of()
        );
        SimulatorSnapshotRequest request = sampleRequest(true, "SMELL_EXHAUST");
        ArgumentCaptor<DiagnosisResult> diagnosisCaptor = ArgumentCaptor.forClass(DiagnosisResult.class);

        when(simulatorSnapshotMapper.toAiDiagnosisRequest(any())).thenReturn(aiRequest);
        when(diagnosisClient.requestDiagnosis(aiRequest)).thenThrow(new UnsupportedOperationException("not implemented"));
        when(gptEnrichmentService.enrichIfWatch(any(), any())).thenReturn(Optional.empty());
        when(dashboardDiagnosisMapper.toDashboardDiagnosisMessage(any(), any())).thenReturn(normalDashboardMessage());
        when(dashboardCompatibilityMapper.toCompatibilityMessage(any(), any(), any())).thenReturn(compatibilityMessage());

        diagnosisOrchestrationService.handleSimulatorSnapshot(request);

        verify(gptEnrichmentService).enrichIfWatch(diagnosisCaptor.capture(), any());
        DiagnosisResult fallbackDiagnosis = diagnosisCaptor.getValue();
        assertEquals(VehicleStatus.WATCH, fallbackDiagnosis.status());
        assertEquals("DIESEL-001", fallbackDiagnosis.vehicleId());
        assertEquals(3, fallbackDiagnosis.evidence().size());
=======
        when(dashboardDiagnosisMapper.toDashboardDiagnosisMessage(any(), any(), any())).thenReturn(normalDashboardMessage());
        when(dashboardCompatibilityMapper.toCompatibilityMessage(any(), any(), any())).thenReturn(compatibilityMessage());
        when(diagnosisHistoryService.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        diagnosisOrchestrationService.handleSimulatorSnapshot(sampleRequest(false, "NORMAL"));

        verify(diagnosisClient).requestDiagnosis(aiRequest);
        verify(gptEnrichmentService).enrichIfWatch(diagnosisResult, aiRequest);
        verify(dashboardDiagnosisMapper).toDashboardDiagnosisMessage(any(), any(), any());
        verify(diagnosisHistoryService).save(any());
>>>>>>> theirs
        verify(dashboardPushService).pushLightTelemetry(any());
        verify(dashboardPushService).pushDiagnosis(any());
        verify(dashboardPushService).pushDashboardCompatibility(any());
    }

    @Test
<<<<<<< ours
    void continuesWithoutGuidanceWhenGptFails() {
        AiDiagnosisRequest aiRequest = new AiDiagnosisRequest(
                "DIESEL-001",
                OffsetDateTime.parse("2026-05-14T12:00:00Z"),
                "VIRTUAL_HPC",
                "SMELL_EXHAUST",
                true,
                10,
                1,
                List.of()
        );
        DiagnosisResult diagnosisResult = new DiagnosisResult(
                "DIESEL-001",
                Instant.parse("2026-05-14T12:00:00Z"),
                VehicleStatus.WATCH,
                0.67,
                0.22,
                List.of(),
                0.68,
                List.of()
        );

        when(simulatorSnapshotMapper.toAiDiagnosisRequest(any())).thenReturn(aiRequest);
        when(diagnosisClient.requestDiagnosis(aiRequest)).thenReturn(diagnosisResult);
        when(gptEnrichmentService.enrichIfWatch(diagnosisResult, aiRequest))
                .thenThrow(new IllegalStateException("gpt unavailable"));
        when(dashboardDiagnosisMapper.toDashboardDiagnosisMessage(diagnosisResult, Optional.empty()))
                .thenReturn(normalDashboardMessage());
        when(dashboardCompatibilityMapper.toCompatibilityMessage(any(), any(), any())).thenReturn(compatibilityMessage());

        diagnosisOrchestrationService.handleSimulatorSnapshot(sampleRequest(true, "SMELL_EXHAUST"));

        verify(dashboardDiagnosisMapper, times(1)).toDashboardDiagnosisMessage(diagnosisResult, Optional.empty());
        verify(dashboardPushService, times(1)).pushLightTelemetry(any());
        verify(dashboardPushService, times(1)).pushDiagnosis(any());
        verify(dashboardPushService, times(1)).pushDashboardCompatibility(any());
    }

    @Test
    void usesSimulatorDrivingStateGearForLegacyTrackBTelemetry() {
=======
    void publishesLegacyAutoResultUsingSimulatorGear() {
>>>>>>> theirs
        LegacyTrackBRequest request = new LegacyTrackBRequest(
                "DIESEL-001",
                OffsetDateTime.parse("2026-05-14T12:00:00Z"),
                OffsetDateTime.parse("2026-05-14T12:00:10Z"),
                new LegacyEcuSignals(42.0, 69.0, 8.0, 1.56, 6.82, 12.0, 0.5, 5.1, 2.14, 256.47, 45.0),
                new LegacyNodeSignals(3200.0, 78.0, 45.0, 40.0, 45.0, 0.0),
                "SMELL_EXHAUST"
        );
        ArgumentCaptor<LightTelemetryMessage> telemetryCaptor = ArgumentCaptor.forClass(LightTelemetryMessage.class);

        when(gptEnrichmentService.enrichIfWatch(any(), any())).thenReturn(Optional.empty());
<<<<<<< ours
        when(dashboardDiagnosisMapper.toDashboardDiagnosisMessage(any(), eq(Optional.empty())))
                .thenReturn(normalDashboardMessage());
        when(dashboardCompatibilityMapper.toCompatibilityMessage(any(), any(), any())).thenReturn(compatibilityMessage());
=======
        when(dashboardDiagnosisMapper.toDashboardDiagnosisMessage(any(), any(), any())).thenReturn(watchDashboardMessage());
        when(dashboardCompatibilityMapper.toCompatibilityMessage(any(), any(), any())).thenReturn(compatibilityMessage());
        when(diagnosisHistoryService.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
>>>>>>> theirs
        when(simulatorClient.getDrivingState()).thenReturn(Optional.of(new SimulatorDrivingState(18420.7, 0, 820, "P")));

        diagnosisOrchestrationService.handleLegacyTrackBRequest(request);

        verify(dashboardPushService).pushLightTelemetry(telemetryCaptor.capture());
<<<<<<< ours
        LightTelemetryMessage telemetry = telemetryCaptor.getValue();
        assertEquals("P", telemetry.gear());
        assertEquals(78, telemetry.speed());
        assertEquals(3200, telemetry.rpm());
        verify(dashboardPushService).pushDiagnosis(any());
=======
        assertEquals("P", telemetryCaptor.getValue().gear());
        verifyDashboardHistoryInteractions();
    }

    @Test
    void returnsManualDiagnosisJobIdAndPublishesManualResult() {
        when(simulatorClient.getLatestControl()).thenReturn(Optional.of(
                new SimulatorLatestControl("DIESEL-001", "P", "SMELL_EXHAUST", "배기 냄새", true, 0, 100)
        ));
        when(simulatorClient.getDrivingState()).thenReturn(Optional.of(
                new SimulatorDrivingState(18420.7, 0, 820, "P")
        ));
        when(gptEnrichmentService.enrichIfWatch(any(), any())).thenReturn(Optional.of(
                new WatchGuidance(List.of("체크 1"), "안전한 곳에 정차하세요.", List.of("정차", "점검"), "5만원", "수동 진단 결과입니다.")
        ));
        when(dashboardDiagnosisMapper.toDashboardDiagnosisMessage(any(), any(), any())).thenAnswer(invocation -> {
            DiagnosisMessageContext context = invocation.getArgument(2);
            return new DashboardDiagnosisMessage(
                    "diag-manual",
                    Instant.parse("2026-05-14T12:00:00Z"),
                    false,
                    VehicleStatus.WATCH,
                    context.triggerType(),
                    context.jobId(),
                    "배기 냄새",
                    78,
                    "수동 진단 결과입니다.",
                    List.of(),
                    List.of(),
                    List.of(),
                    null
            );
        });
        when(dashboardCompatibilityMapper.toCompatibilityMessage(any(), any(), any())).thenReturn(compatibilityMessage());
        when(diagnosisHistoryService.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        String jobId = diagnosisOrchestrationService.handleManualDiagnosisRequest(
                new ManualDiagnosisRequest("DIESEL-001", "dashboard", "manual-start")
        );

        assertEquals(36, jobId.length());
        verify(dashboardDiagnosisMapper).toDashboardDiagnosisMessage(any(), any(), any());
        verify(diagnosisHistoryService).save(any());
        verify(dashboardPushService).pushDiagnosis(any());
    }

    private void verifyDashboardHistoryInteractions() {
        verify(diagnosisHistoryService).save(any());
        verify(dashboardPushService).pushDiagnosis(any());
        verify(dashboardPushService).pushDashboardCompatibility(any());
>>>>>>> theirs
    }

    private DashboardDiagnosisMessage normalDashboardMessage() {
        return new DashboardDiagnosisMessage(
<<<<<<< ours
                VehicleStatus.NORMAL,
                "정상 주행 상태",
                0,
                "현재 수집된 기준에서는 정상 범위입니다.",
=======
                "diag-normal",
                Instant.parse("2026-05-14T12:00:00Z"),
                true,
                VehicleStatus.NORMAL,
                DiagnosisTriggerType.AUTO,
                null,
                "정상 주행 상태",
                98,
                "현재 수집된 기준값에서는 정상 범위입니다.",
                List.of(),
                List.of(),
                List.of(),
                null
        );
    }

    private DashboardDiagnosisMessage watchDashboardMessage() {
        return new DashboardDiagnosisMessage(
                "diag-watch",
                Instant.parse("2026-05-14T12:00:10Z"),
                false,
                VehicleStatus.WATCH,
                DiagnosisTriggerType.AUTO,
                null,
                "배기 냄새",
                78,
                "주의가 필요한 결과입니다.",
>>>>>>> theirs
                List.of(),
                List.of(),
                List.of(),
                null
        );
    }

    private DashboardCompatibilityMessage compatibilityMessage() {
        return new DashboardCompatibilityMessage(null, null, null);
    }

    private SimulatorSnapshotRequest sampleRequest(boolean scenarioActive, String scenarioId) {
        return new SimulatorSnapshotRequest(
                "DIESEL-001",
                OffsetDateTime.parse("2026-05-14T12:00:00Z"),
                "VIRTUAL_HPC",
                scenarioId,
                "정상 주행",
                scenarioActive,
                10,
                1,
                List.of(
                        new SimulatorSnapshotSample(
                                0,
                                new SimulatorDrivingState(18420.7, 78, 3200, "D"),
                                new SimulatorEcuGroups(
                                        new EngineEcuSnapshot(42.0, 69.0, 1.56),
                                        new AirIntakeEcuSnapshot(8.03, 45.0, 6.82),
                                        new ExhaustEcuSnapshot(12.0, 0.5, 5.1, 2.14, 256.47)
                                )
                        )
                )
        );
    }
}

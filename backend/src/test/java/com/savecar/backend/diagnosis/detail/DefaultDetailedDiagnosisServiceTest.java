package com.savecar.backend.diagnosis.detail;

import com.savecar.backend.common.DiagnosisTriggerType;
import com.savecar.backend.common.VehicleStatus;
import com.savecar.backend.diagnosis.detail.dto.DetailedDiagnosisAnswerRequest;
import com.savecar.backend.diagnosis.detail.dto.DetailedDiagnosisAnswerResponse;
import com.savecar.backend.diagnosis.detail.dto.DetailedDiagnosisStartResponse;
import com.savecar.backend.gpt.DefaultDetailedDiagnosisGptService;
import com.savecar.backend.gpt.DetailedDiagnosisGptService;
import com.savecar.backend.gpt.client.StubDetailedDiagnosisGptClient;
import com.savecar.backend.history.DiagnosisHistoryService;
import com.savecar.backend.simulator.client.SimulatorClient;
import com.savecar.backend.simulator.dto.SimulatorLatestControl;
import com.savecar.backend.websocket.DashboardDiagnosisMessage;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DefaultDetailedDiagnosisServiceTest {

    @Test
    void rejectsStartWhenGearIsNotP() {
        DiagnosisHistoryService historyService = Mockito.mock(DiagnosisHistoryService.class);
        DiagnosisContextService contextService = new InMemoryDiagnosisContextService();
        DetailedDiagnosisSessionService sessionService = new InMemoryDetailedDiagnosisSessionService();
        DetailedDiagnosisScoreCalculator calculator = new DetailedDiagnosisScoreCalculator();
        DetailedDiagnosisGptService gptService = new DefaultDetailedDiagnosisGptService(new StubDetailedDiagnosisGptClient());
        SimulatorClient simulatorClient = Mockito.mock(SimulatorClient.class);

        DefaultDetailedDiagnosisService service = new DefaultDetailedDiagnosisService(
                historyService,
                contextService,
                sessionService,
                calculator,
                gptService,
                simulatorClient
        );

        when(historyService.findByDiagnosisId("diag-1")).thenReturn(Optional.of(watchMessage("diag-1", false)));
        when(simulatorClient.getLatestControl()).thenReturn(Optional.of(
                new SimulatorLatestControl("DIESEL-001", "D", "COOLING_DEGRADATION", "manual", "냉각 성능 저하", true, 0, 0)
        ));

        assertThrows(DetailedDiagnosisConflictException.class, () -> service.startSession("diag-1"));
    }

    @Test
    void startsSessionAndFinalizesAfterAnsweringAllQuestions() {
        DiagnosisHistoryService historyService = Mockito.mock(DiagnosisHistoryService.class);
        DiagnosisContextService contextService = new InMemoryDiagnosisContextService();
        DetailedDiagnosisSessionService sessionService = new InMemoryDetailedDiagnosisSessionService();
        DetailedDiagnosisScoreCalculator calculator = new DetailedDiagnosisScoreCalculator();
        DetailedDiagnosisGptService gptService = new DefaultDetailedDiagnosisGptService(new StubDetailedDiagnosisGptClient());
        SimulatorClient simulatorClient = Mockito.mock(SimulatorClient.class);

        DefaultDetailedDiagnosisService service = new DefaultDetailedDiagnosisService(
                historyService,
                contextService,
                sessionService,
                calculator,
                gptService,
                simulatorClient
        );

        when(historyService.findByDiagnosisId("diag-1"))
                .thenReturn(Optional.of(watchMessage("diag-1", false)))
                .thenReturn(Optional.of(watchMessage("diag-1", true)));
        when(simulatorClient.getLatestControl()).thenReturn(Optional.of(
                new SimulatorLatestControl("DIESEL-001", "P", "COOLING_DEGRADATION", "manual", "냉각 성능 저하", true, 0, 0)
        ));

        contextService.save(new DiagnosisContext(
                "diag-1",
                "DIESEL-001",
                Instant.parse("2026-05-28T03:00:00Z"),
                VehicleStatus.WATCH,
                List.of(DetailedDiagnosisFeatureCatalog.ENGINE_COOLANT_TEMPERATURE, DetailedDiagnosisFeatureCatalog.VOLTAGE),
                Map.of(
                        DetailedDiagnosisFeatureCatalog.ENGINE_COOLANT_TEMPERATURE, 2.4,
                        DetailedDiagnosisFeatureCatalog.VOLTAGE, 1.8
                ),
                Map.of(
                        DetailedDiagnosisFeatureCatalog.ENGINE_COOLANT_TEMPERATURE, 1.0,
                        DetailedDiagnosisFeatureCatalog.VOLTAGE, 1.0
                ),
                Map.of(
                        DetailedDiagnosisFeatureCatalog.ENGINE_COOLANT_TEMPERATURE, 1.75,
                        DetailedDiagnosisFeatureCatalog.VOLTAGE, 1.15
                ),
                Map.of(
                        DetailedDiagnosisFeatureCatalog.EXHAUST, 0.30,
                        DetailedDiagnosisFeatureCatalog.COOLING, 0.70
                ),
                List.of(),
                List.of(Map.of())
        ));

        DetailedDiagnosisStartResponse start = service.startSession("diag-1");

        assertNotNull(start.sessionId());
        assertEquals(4, start.questionCount());
        assertEquals(1, start.questionIndex());
        assertFalse(start.reviewed());

        DetailedDiagnosisAnswerResponse response = null;
        String[] answers = {"YES", "YES", "NO", "YES"};
        String currentQuestionId = start.currentQuestion().id();
        for (String answer : answers) {
            response = service.answerQuestion("diag-1", new DetailedDiagnosisAnswerRequest(
                    start.sessionId(),
                    currentQuestionId,
                    answer
            ));
            if (!response.completed()) {
                currentQuestionId = response.nextQuestion().id();
            }
        }

        assertNotNull(response);
        assertTrue(response.completed());
        assertTrue(response.reviewed());
        assertNotNull(response.finalResult());
        verify(historyService).markReviewed("diag-1");
    }

    @Test
    void enrichesHistoryDiagnosisWithQuestionsForFrontendCompatibility() {
        DiagnosisHistoryService historyService = Mockito.mock(DiagnosisHistoryService.class);
        DiagnosisContextService contextService = new InMemoryDiagnosisContextService();
        DetailedDiagnosisSessionService sessionService = new InMemoryDetailedDiagnosisSessionService();
        DetailedDiagnosisScoreCalculator calculator = new DetailedDiagnosisScoreCalculator();
        DetailedDiagnosisGptService gptService = new DefaultDetailedDiagnosisGptService(new StubDetailedDiagnosisGptClient());
        SimulatorClient simulatorClient = Mockito.mock(SimulatorClient.class);

        DefaultDetailedDiagnosisService service = new DefaultDetailedDiagnosisService(
                historyService,
                contextService,
                sessionService,
                calculator,
                gptService,
                simulatorClient
        );

        DashboardDiagnosisMessage baseMessage = watchMessage("diag-compat", false);

        when(historyService.findByDiagnosisId("diag-compat")).thenReturn(Optional.of(baseMessage));
        when(simulatorClient.getLatestControl()).thenReturn(Optional.of(
                new SimulatorLatestControl("DIESEL-001", "P", "COOLING_DEGRADATION", "manual", "냉각 성능 저하", true, 0, 0)
        ));

        contextService.save(new DiagnosisContext(
                "diag-compat",
                "DIESEL-001",
                Instant.parse("2026-05-28T03:00:00Z"),
                VehicleStatus.WATCH,
                List.of(DetailedDiagnosisFeatureCatalog.ENGINE_COOLANT_TEMPERATURE, DetailedDiagnosisFeatureCatalog.VOLTAGE),
                Map.of(
                        DetailedDiagnosisFeatureCatalog.ENGINE_COOLANT_TEMPERATURE, 2.4,
                        DetailedDiagnosisFeatureCatalog.VOLTAGE, 1.8
                ),
                Map.of(
                        DetailedDiagnosisFeatureCatalog.ENGINE_COOLANT_TEMPERATURE, 1.0,
                        DetailedDiagnosisFeatureCatalog.VOLTAGE, 1.0
                ),
                Map.of(
                        DetailedDiagnosisFeatureCatalog.ENGINE_COOLANT_TEMPERATURE, 1.75,
                        DetailedDiagnosisFeatureCatalog.VOLTAGE, 1.15
                ),
                Map.of(
                        DetailedDiagnosisFeatureCatalog.EXHAUST, 0.30,
                        DetailedDiagnosisFeatureCatalog.COOLING, 0.70
                ),
                List.of(),
                List.of(Map.of())
        ));

        DashboardDiagnosisMessage enriched = service.enrichDiagnosisDetail(baseMessage);

        assertFalse(enriched.checklist().isEmpty());
        assertFalse(enriched.causes().isEmpty());
        assertFalse(enriched.evidence().isEmpty());
    }

    private DashboardDiagnosisMessage watchMessage(String diagnosisId, boolean reviewed) {
        return new DashboardDiagnosisMessage(
                diagnosisId,
                Instant.parse("2026-05-28T03:00:00Z"),
                reviewed,
                VehicleStatus.WATCH,
                DiagnosisTriggerType.AUTO,
                null,
                "냉각 성능 저하",
                81,
                "주의가 필요한 이상 징후가 감지되었습니다.",
                List.of(),
                List.of(),
                List.of(),
                null
        );
    }
}

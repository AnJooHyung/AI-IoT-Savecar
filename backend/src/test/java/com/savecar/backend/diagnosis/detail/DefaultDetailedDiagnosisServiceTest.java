package com.savecar.backend.diagnosis.detail;

import com.savecar.backend.common.DiagnosisTriggerType;
import com.savecar.backend.common.VehicleStatus;
import com.savecar.backend.diagnosis.detail.dto.DetailedDiagnosisAnswerRequest;
import com.savecar.backend.diagnosis.detail.dto.DetailedDiagnosisAnswerResponse;
import com.savecar.backend.diagnosis.detail.dto.DetailedDiagnosisStartResponse;
import com.savecar.backend.diagnosis.dto.CauseCandidate;
import com.savecar.backend.diagnosis.dto.EvidenceItem;
import com.savecar.backend.gpt.DefaultDetailedDiagnosisGptService;
import com.savecar.backend.gpt.DetailedDiagnosisGptService;
import com.savecar.backend.gpt.client.StubDetailedDiagnosisGptClient;
import com.savecar.backend.history.DiagnosisHistoryService;
import com.savecar.backend.simulator.client.SimulatorClient;
import com.savecar.backend.simulator.dto.SimulatorLatestControl;
import com.savecar.backend.websocket.DashboardDiagnosisMessage;
import com.savecar.backend.websocket.DiagnosisCauseView;
import com.savecar.backend.websocket.DiagnosisChecklistItemView;
import com.savecar.backend.websocket.DiagnosisEvidenceView;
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
        DefaultDetailedDiagnosisService service = newService();
        DiagnosisHistoryService historyService = historyService(service);
        SimulatorClient simulatorClient = simulatorClient(service);

        when(historyService.findByDiagnosisId("diag-1")).thenReturn(Optional.of(watchMessage("diag-1", false)));
        when(simulatorClient.getLatestControl()).thenReturn(Optional.of(
                new SimulatorLatestControl("DIESEL-001", "D", "COOLING_DEGRADATION", "manual", "coolant smell", true, 0, 0)
        ));

        assertThrows(DetailedDiagnosisConflictException.class, () -> service.startSession("diag-1"));
    }

    @Test
    void startsSessionAndFinalizesAfterAnsweringAllQuestions() {
        DiagnosisHistoryService historyService = Mockito.mock(DiagnosisHistoryService.class);
        DiagnosisContextService contextService = new InMemoryDiagnosisContextService();
        DetailedDiagnosisSessionService sessionService = new InMemoryDetailedDiagnosisSessionService();
        DetailedDiagnosisGptService gptService = new DefaultDetailedDiagnosisGptService(new StubDetailedDiagnosisGptClient());
        SimulatorClient simulatorClient = Mockito.mock(SimulatorClient.class);

        DefaultDetailedDiagnosisService service = new DefaultDetailedDiagnosisService(
                historyService,
                contextService,
                sessionService,
                new DetailedDiagnosisScoreCalculator(),
                gptService,
                simulatorClient
        );

        when(historyService.findByDiagnosisId("diag-1"))
                .thenReturn(Optional.of(watchMessage("diag-1", false)))
                .thenReturn(Optional.of(watchMessage("diag-1", true)));
        when(simulatorClient.getLatestControl()).thenReturn(Optional.of(
                new SimulatorLatestControl("DIESEL-001", "P", "COOLING_DEGRADATION", "manual", "coolant smell", true, 0, 0)
        ));

        contextService.save(sampleContext("diag-1"));

        DetailedDiagnosisStartResponse start = service.startSession("diag-1");

        assertNotNull(start.sessionId());
        assertEquals(3, start.questionCount());
        assertEquals(1, start.questionIndex());
        assertFalse(start.reviewed());
        assertFalse(start.scenarioCandidates().isEmpty());
        assertFalse(start.ecuCandidates().isEmpty());

        DetailedDiagnosisAnswerResponse response = null;
        String[] answers = {"YES", "YES", "NO"};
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
        assertFalse(response.scenarioCandidates().isEmpty());
        assertFalse(response.ecuCandidates().isEmpty());
        verify(historyService).markReviewed("diag-1");
    }

    @Test
    void enrichesHistoryDiagnosisWithQuestionsForFrontendCompatibility() {
        DiagnosisHistoryService historyService = Mockito.mock(DiagnosisHistoryService.class);
        DiagnosisContextService contextService = new InMemoryDiagnosisContextService();
        DetailedDiagnosisSessionService sessionService = new InMemoryDetailedDiagnosisSessionService();
        DetailedDiagnosisGptService gptService = new DefaultDetailedDiagnosisGptService(new StubDetailedDiagnosisGptClient());
        SimulatorClient simulatorClient = Mockito.mock(SimulatorClient.class);

        DefaultDetailedDiagnosisService service = new DefaultDetailedDiagnosisService(
                historyService,
                contextService,
                sessionService,
                new DetailedDiagnosisScoreCalculator(),
                gptService,
                simulatorClient
        );

        DashboardDiagnosisMessage baseMessage = watchMessage("diag-compat", false);
        when(historyService.findByDiagnosisId("diag-compat")).thenReturn(Optional.of(baseMessage));
        when(simulatorClient.getLatestControl()).thenReturn(Optional.of(
                new SimulatorLatestControl("DIESEL-001", "P", "COOLING_DEGRADATION", "manual", "coolant smell", true, 0, 0)
        ));

        contextService.save(sampleContext("diag-compat"));

        DashboardDiagnosisMessage enriched = service.enrichDiagnosisDetail(baseMessage);

        assertFalse(enriched.checklist().isEmpty());
        assertFalse(enriched.causes().isEmpty());
        assertFalse(enriched.evidence().isEmpty());
    }

    private DefaultDetailedDiagnosisService newService() {
        DiagnosisHistoryService historyService = Mockito.mock(DiagnosisHistoryService.class);
        DiagnosisContextService contextService = new InMemoryDiagnosisContextService();
        DetailedDiagnosisSessionService sessionService = new InMemoryDetailedDiagnosisSessionService();
        DetailedDiagnosisGptService gptService = new DefaultDetailedDiagnosisGptService(new StubDetailedDiagnosisGptClient());
        SimulatorClient simulatorClient = Mockito.mock(SimulatorClient.class);
        return new DefaultDetailedDiagnosisService(
                historyService,
                contextService,
                sessionService,
                new DetailedDiagnosisScoreCalculator(),
                gptService,
                simulatorClient
        );
    }

    private DiagnosisHistoryService historyService(DefaultDetailedDiagnosisService service) {
        return (DiagnosisHistoryService) org.springframework.test.util.ReflectionTestUtils.getField(service, "diagnosisHistoryService");
    }

    private SimulatorClient simulatorClient(DefaultDetailedDiagnosisService service) {
        return (SimulatorClient) org.springframework.test.util.ReflectionTestUtils.getField(service, "simulatorClient");
    }

    private DiagnosisContext sampleContext(String diagnosisId) {
        return new DiagnosisContext(
                diagnosisId,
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
                        DetailedDiagnosisFeatureCatalog.ENGINE_COOLANT_TEMPERATURE, 175.0,
                        DetailedDiagnosisFeatureCatalog.VOLTAGE, 115.0
                ),
                Map.of(
                        "cooling-degradation", 84.0,
                        "exhaust-catalyst-overheat", 68.0
                ),
                List.of(
                        new CauseCandidate(
                                "cooling-degradation",
                                "Cooling degradation",
                                84.0,
                                1,
                                84,
                                78,
                                84,
                                "Cooling-system signals dominate.",
                                List.of("Coolant temperature is elevated"),
                                List.of("Check coolant level")
                        ),
                        new CauseCandidate(
                                "exhaust-catalyst-overheat",
                                "Exhaust catalyst overheat",
                                68.0,
                                2,
                                68,
                                61,
                                68,
                                "Exhaust-side evidence remains secondary.",
                                List.of("Exhaust-side heat increased"),
                                List.of("Check exhaust area for heat and odor")
                        )
                ),
                List.of(
                        new EvidenceItem("COOLANT_TEMP", 175.0, 120.0, 55.0),
                        new EvidenceItem("VOLTAGE", 115.0, 80.0, 35.0)
                ),
                List.of(Map.of())
        );
    }

    private DashboardDiagnosisMessage watchMessage(String diagnosisId, boolean reviewed) {
        return new DashboardDiagnosisMessage(
                diagnosisId,
                Instant.parse("2026-05-28T03:00:00Z"),
                reviewed,
                VehicleStatus.WATCH,
                DiagnosisTriggerType.AUTO,
                null,
                "Cooling degradation",
                84,
                "Please inspect the cooling system.",
                List.of(new DiagnosisEvidenceView("COOLANT_TEMP", "Coolant temperature", "175.0", "120.0", "Above baseline")),
                List.of(new DiagnosisCauseView("cooling-degradation", "Cooling degradation", 84)),
                List.of(new DiagnosisChecklistItemView("q1", "Has the coolant warning lamp appeared?")),
                null
        );
    }
}

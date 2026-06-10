package com.savecar.backend.diagnosis.controller;

import com.savecar.backend.diagnosis.ManualSymptomDiagnosisService;
import com.savecar.backend.diagnosis.detail.DetailedDiagnosisConflictException;
import com.savecar.backend.diagnosis.detail.DetailedDiagnosisService;
import com.savecar.backend.diagnosis.detail.dto.DetailedDiagnosisCandidateView;
import com.savecar.backend.diagnosis.detail.dto.DetailedDiagnosisQuestionView;
import com.savecar.backend.diagnosis.detail.dto.DetailedDiagnosisStartResponse;
import com.savecar.backend.diagnosis.dto.CauseCandidate;
import com.savecar.backend.diagnosis.dto.ManualSymptomDiagnosisResponse;
import com.savecar.backend.history.DiagnosisHistoryService;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(DiagnosesController.class)
class DiagnosesControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private DiagnosisHistoryService diagnosisHistoryService;

    @MockBean
    private DetailedDiagnosisService detailedDiagnosisService;

    @MockBean
    private ManualSymptomDiagnosisService manualSymptomDiagnosisService;

    @Test
    void startsManualDiagnosisAndReturnsStructuredResult() throws Exception {
        when(manualSymptomDiagnosisService.diagnose(any()))
                .thenReturn(new ManualSymptomDiagnosisResponse(
                        "MANUAL_CHECK",
                        "MANUAL_CHECK",
                        "burning smell while driving",
                        "Manual symptom-based diagnosis result.",
                        List.of(new CauseCandidate(
                                "exhaust-overheat",
                                "Exhaust overheat",
                                82.0,
                                1,
                                82,
                                74,
                                null,
                                "Odor matches exhaust heat symptoms.",
                                List.of("Burning smell"),
                                List.of("Inspect exhaust area")
                        )),
                        List.of("Reduce driving load", "Inspect exhaust area"),
                        true,
                        "This is a symptom-based manual diagnosis."
                ));

        mockMvc.perform(post("/api/diagnoses/manual")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "vehicleId": "DIESEL-001",
                                  "userSymptom": "burning smell while driving"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.diagnosisType").value("MANUAL_CHECK"))
                .andExpect(jsonPath("$.status").value("MANUAL_CHECK"))
                .andExpect(jsonPath("$.rankedCauses[0].label").value("Exhaust overheat"));
    }

    @Test
    void returnsBadRequestWhenManualDiagnosisPayloadIsInvalid() throws Exception {
        mockMvc.perform(post("/api/diagnoses/manual")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "vehicleId": "DIESEL-001",
                                  "userSymptom": ""
                                }
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void returnsPendingCount() throws Exception {
        when(diagnosisHistoryService.countPendingWatch()).thenReturn(2L);

        mockMvc.perform(get("/api/diagnoses/pending-count"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.count").value(2));
    }

    @Test
    void startsDetailedDiagnosisSession() throws Exception {
        when(detailedDiagnosisService.startSession("diag-1")).thenReturn(new DetailedDiagnosisStartResponse(
                "session-1",
                "diag-1",
                false,
                "COOLING_DEGRADATION",
                "냉각 성능 저하",
                List.of(new DetailedDiagnosisCandidateView("ENGINE_COOLANT_TEMPERATURE", "EngineCoolantTemperature", 48.0, 125.0)),
                List.of(new DetailedDiagnosisCandidateView("COOLING_DEGRADATION", "Cooling", 84.0, 84.0)),
                List.of(new DetailedDiagnosisQuestionView("q1", "Has the coolant warning lamp appeared?", List.of("YES", "NO", "UNKNOWN"))),
                new DetailedDiagnosisQuestionView("q1", "Has the coolant warning lamp appeared?", List.of("YES", "NO", "UNKNOWN")),
                1,
                3
        ));

        mockMvc.perform(post("/api/diagnoses/diag-1/detail/start"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sessionId").value("session-1"))
                .andExpect(jsonPath("$.diagnosisId").value("diag-1"))
                .andExpect(jsonPath("$.questionCount").value(3))
                .andExpect(jsonPath("$.currentQuestion.id").value("q1"));
    }

    @Test
    void returnsConflictWhenDetailedDiagnosisCannotStart() throws Exception {
        when(detailedDiagnosisService.startSession("diag-1"))
                .thenThrow(new DetailedDiagnosisConflictException("Detailed diagnosis can start only when the gear is P."));

        mockMvc.perform(post("/api/diagnoses/diag-1/detail/start"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Detailed diagnosis can start only when the gear is P."));

        verify(detailedDiagnosisService).startSession("diag-1");
    }
}

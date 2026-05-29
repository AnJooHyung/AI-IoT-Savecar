package com.savecar.backend.diagnosis.controller;

import com.savecar.backend.diagnosis.DiagnosisOrchestrationService;
import com.savecar.backend.diagnosis.ManualDiagnosisStartRejectedException;
import com.savecar.backend.diagnosis.detail.DetailedDiagnosisConflictException;
import com.savecar.backend.diagnosis.detail.DetailedDiagnosisService;
import com.savecar.backend.diagnosis.detail.dto.DetailedDiagnosisCandidateView;
import com.savecar.backend.diagnosis.detail.dto.DetailedDiagnosisQuestionView;
import com.savecar.backend.diagnosis.detail.dto.DetailedDiagnosisStartResponse;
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
    private DiagnosisOrchestrationService diagnosisOrchestrationService;

    @MockBean
    private DetailedDiagnosisService detailedDiagnosisService;

    @Test
    void startsManualDiagnosisAndReturnsJobId() throws Exception {
        when(diagnosisOrchestrationService.handleManualDiagnosisRequest(any()))
                .thenReturn("manual-job-001");

        mockMvc.perform(post("/api/diagnoses/manual"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.jobId").value("manual-job-001"))
                .andExpect(jsonPath("$.status").value("STARTED"));
    }

    @Test
    void returnsConflictWhenManualDiagnosisCannotStart() throws Exception {
        when(diagnosisOrchestrationService.handleManualDiagnosisRequest(any()))
                .thenThrow(new ManualDiagnosisStartRejectedException("manual-start-rejected"));

        mockMvc.perform(post("/api/diagnoses/manual").contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").exists());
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
                List.of(new DetailedDiagnosisCandidateView("ENGINE_COOLANT_TEMPERATURE", "EngineCoolantTemperature", 48)),
                List.of(new DetailedDiagnosisCandidateView("COOLING_DEGRADATION", "냉각 성능 저하", 64)),
                new DetailedDiagnosisQuestionView("q1", "계기판에 냉각수온 경고가 켜져 있나요?", List.of("YES", "NO", "UNKNOWN")),
                1,
                4
        ));

        mockMvc.perform(post("/api/diagnoses/diag-1/detail/start"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sessionId").value("session-1"))
                .andExpect(jsonPath("$.diagnosisId").value("diag-1"))
                .andExpect(jsonPath("$.questionCount").value(4))
                .andExpect(jsonPath("$.currentQuestion.id").value("q1"));
    }

    @Test
    void returnsConflictWhenDetailedDiagnosisCannotStart() throws Exception {
        when(detailedDiagnosisService.startSession("diag-1"))
                .thenThrow(new DetailedDiagnosisConflictException("P 상태에서만 시작할 수 있습니다."));

        mockMvc.perform(post("/api/diagnoses/diag-1/detail/start"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("P 상태에서만 시작할 수 있습니다."));

        verify(detailedDiagnosisService).startSession("diag-1");
    }
}

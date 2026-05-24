package com.savecar.backend.diagnosis.controller;

import com.savecar.backend.diagnosis.DiagnosisOrchestrationService;
import com.savecar.backend.diagnosis.ManualDiagnosisStartRejectedException;
import com.savecar.backend.history.DiagnosisHistoryService;
import com.savecar.backend.websocket.DashboardDiagnosisMessage;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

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

    @Test
    void startsManualDiagnosisAndReturnsJobId() throws Exception {
        when(diagnosisOrchestrationService.handleManualDiagnosisRequest(org.mockito.ArgumentMatchers.any()))
                .thenReturn("manual-job-001");

        mockMvc.perform(post("/api/diagnoses/manual"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.jobId").value("manual-job-001"))
                .andExpect(jsonPath("$.status").value("STARTED"));
    }

    @Test
    void returnsConflictWhenManualDiagnosisCannotStart() throws Exception {
        when(diagnosisOrchestrationService.handleManualDiagnosisRequest(org.mockito.ArgumentMatchers.any()))
                .thenThrow(new ManualDiagnosisStartRejectedException("최근 유효한 주행 10초 데이터가 없어 수동 진단을 시작할 수 없습니다."));

        mockMvc.perform(post("/api/diagnoses/manual").contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("최근 유효한 주행 10초 데이터가 없어 수동 진단을 시작할 수 없습니다."));
    }

    @Test
    void returnsPendingCount() throws Exception {
        when(diagnosisHistoryService.countPendingWatch()).thenReturn(2L);

        mockMvc.perform(get("/api/diagnoses/pending-count"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.count").value(2));
    }
}

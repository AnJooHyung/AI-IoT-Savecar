package com.savecar.backend.diagnosis.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.savecar.backend.diagnosis.DiagnosisOrchestrationService;
import com.savecar.backend.simulator.dto.ManualDiagnosisRequest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(DashboardDiagnosisController.class)
class DashboardDiagnosisControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private DiagnosisOrchestrationService diagnosisOrchestrationService;

    @Test
    void acceptsManualDiagnosisRequest() throws Exception {
        ManualDiagnosisRequest request = new ManualDiagnosisRequest("DIESEL-001", "dashboard", "manual-check");

        mockMvc.perform(post("/api/dashboard/diagnosis/request")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isAccepted());

        verify(diagnosisOrchestrationService, times(1)).handleManualDiagnosisRequest(any(ManualDiagnosisRequest.class));
    }
}

package com.savecar.backend.telemetry.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.savecar.backend.telemetry.dto.LightTelemetryRequest;
import com.savecar.backend.telemetry.service.LightTelemetryService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(LightTelemetryController.class)
class LightTelemetryControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private LightTelemetryService lightTelemetryService;

    @Test
    void acceptsValidPayload() throws Exception {
        LightTelemetryRequest request = new LightTelemetryRequest("demo-car-001", 78, 3200, "D");

        mockMvc.perform(post("/api/telemetry/light")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isAccepted());

        verify(lightTelemetryService, times(1)).handleLightTelemetry(any(LightTelemetryRequest.class));
    }

    @Test
    void rejectsInvalidGear() throws Exception {
        String payload = """
                {
                  "vehicleId": "demo-car-001",
                  "speedKmh": 78,
                  "rpm": 3200,
                  "gear": "X"
                }
                """;

        mockMvc.perform(post("/api/telemetry/light")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(lightTelemetryService);
    }
}

package com.savecar.backend.telemetry.service;

import com.savecar.backend.telemetry.dto.LightTelemetryMessage;
import com.savecar.backend.telemetry.dto.LightTelemetryRequest;
import com.savecar.backend.websocket.DashboardPushService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class DefaultLightTelemetryServiceTest {

    @Mock
    private DashboardPushService dashboardPushService;

    @InjectMocks
    private DefaultLightTelemetryService defaultLightTelemetryService;

    @Test
    void broadcastsLightTelemetryImmediately() {
        LightTelemetryRequest request = new LightTelemetryRequest("demo-car-001", 78, 3200, "D");

        defaultLightTelemetryService.handleLightTelemetry(request);

        ArgumentCaptor<LightTelemetryMessage> captor = ArgumentCaptor.forClass(LightTelemetryMessage.class);
        verify(dashboardPushService, times(1)).pushLightTelemetry(captor.capture());

        LightTelemetryMessage message = captor.getValue();
        assertEquals("demo-car-001", message.vehicleId());
        assertEquals(78, message.speed());
        assertEquals(78, message.speedKmh());
        assertEquals(3200, message.rpm());
        assertEquals("D", message.gear());
        assertNotNull(message.receivedAt());
    }
}

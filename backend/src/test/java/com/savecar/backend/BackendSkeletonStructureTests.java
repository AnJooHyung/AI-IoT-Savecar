package com.savecar.backend;

import com.savecar.backend.common.VehicleStatus;
import com.savecar.backend.diagnosis.client.DiagnosisClient;
import com.savecar.backend.gpt.client.GptClient;
import com.savecar.backend.simulator.client.SimulatorClient;
import com.savecar.backend.simulator.controller.SensorDataController;
import com.savecar.backend.telemetry.controller.LightTelemetryController;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class BackendSkeletonStructureTests {

    @Test
    void vehicleStatusSupportsOnlyNormalAndWatch() {
        assertEquals(2, VehicleStatus.values().length);
        assertEquals(VehicleStatus.NORMAL, VehicleStatus.valueOf("NORMAL"));
        assertEquals(VehicleStatus.WATCH, VehicleStatus.valueOf("WATCH"));
    }

    @Test
    void skeletonEntryPointsExist() {
        assertNotNull(LightTelemetryController.class);
        assertNotNull(SensorDataController.class);
        assertNotNull(SimulatorClient.class);
        assertNotNull(DiagnosisClient.class);
        assertNotNull(GptClient.class);
    }
}

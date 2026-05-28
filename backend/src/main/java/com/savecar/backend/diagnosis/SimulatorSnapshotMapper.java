package com.savecar.backend.diagnosis;

import com.savecar.backend.diagnosis.dto.AiDiagnosisRequest;
import com.savecar.backend.diagnosis.dto.AiDiagnosisSample;
import com.savecar.backend.diagnosis.dto.AiDrivingState;
import com.savecar.backend.simulator.dto.SimulatorSnapshotRequest;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
/**
 * simulator snapshot DTO를 AI 진단 요청 DTO로 변환하는 매퍼다.
 */
public class SimulatorSnapshotMapper {

    /**
     * simulator 계약을 AI 친화적인 구조로 정규화해 AI client에 넘길 수 있게 만든다.
     */
    public AiDiagnosisRequest toAiDiagnosisRequest(SimulatorSnapshotRequest request) {
        return new AiDiagnosisRequest(
                request.vehicleId(),
                request.timestamp(),
                request.source(),
                request.scenarioId(),
                request.scenarioActive(),
                request.snapshotWindowSec(),
                request.sampleIntervalSec(),
                request.samples().stream()
                        .map(sample -> new AiDiagnosisSample(
                                sample.offsetSec(),
                                new AiDrivingState(
                                        sample.driving().km(),
                                        sample.driving().speed(),
                                        sample.driving().rpm(),
                                        sample.driving().gear()
                                ),
                                Map.of()
                        ))
                        .toList()
        );
    }
}

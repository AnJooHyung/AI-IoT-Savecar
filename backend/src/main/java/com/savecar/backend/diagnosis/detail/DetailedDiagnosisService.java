package com.savecar.backend.diagnosis.detail;

import com.savecar.backend.diagnosis.detail.dto.DetailedDiagnosisAnswerRequest;
import com.savecar.backend.diagnosis.detail.dto.DetailedDiagnosisAnswerResponse;
import com.savecar.backend.diagnosis.detail.dto.DetailedDiagnosisSessionResponse;
import com.savecar.backend.diagnosis.detail.dto.DetailedDiagnosisStartResponse;
import com.savecar.backend.websocket.DashboardDiagnosisMessage;

public interface DetailedDiagnosisService {

    DetailedDiagnosisStartResponse startSession(String diagnosisId);

    DetailedDiagnosisAnswerResponse answerQuestion(String diagnosisId, DetailedDiagnosisAnswerRequest request);

    DetailedDiagnosisSessionResponse getSession(String diagnosisId);

    DashboardDiagnosisMessage enrichDiagnosisDetail(DashboardDiagnosisMessage diagnosisMessage);
}

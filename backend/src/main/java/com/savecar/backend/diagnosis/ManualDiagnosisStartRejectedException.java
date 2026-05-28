package com.savecar.backend.diagnosis;

/**
 * 수동 진단을 시작할 수 있는 유효 주행 window가 없을 때 사용한다.
 */
public class ManualDiagnosisStartRejectedException extends RuntimeException {

    public ManualDiagnosisStartRejectedException(String message) {
        super(message);
    }
}

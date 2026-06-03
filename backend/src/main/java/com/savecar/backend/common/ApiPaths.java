package com.savecar.backend.common;

/**
 * backend가 외부와 통신할 때 사용하는 HTTP 경로 상수 모음이다.
 *
 * <p>controller와 테스트가 같은 문자열을 공유하도록 묶어 두며,
 * Track A, 자동 진단, 수동 진단, console relay 경로를 한곳에서 관리한다.</p>
 */
public final class ApiPaths {

    public static final String TELEMETRY_BASE = "/api/telemetry";
    public static final String TELEMETRY_LIGHT = "/light";

    public static final String DIAGNOSIS_BASE = "/api/diagnosis";
    public static final String TRACK_B_AUTO = "/track-b/auto";
    public static final String SENSOR_DATA = "/sensor/data";

    public static final String DASHBOARD_BASE = "/api/dashboard";
    public static final String MANUAL_DIAGNOSIS_REQUEST = "/diagnosis/request";

    public static final String DIAGNOSES_BASE = "/api/diagnoses";
    public static final String DIAGNOSES_MANUAL = "/manual";
    public static final String DIAGNOSES_PENDING_COUNT = "/pending-count";
    public static final String DIAGNOSES_REVIEW = "/review";
    public static final String DIAGNOSES_DETAIL = "/detail";
    public static final String DIAGNOSES_DETAIL_START = "/start";
    public static final String DIAGNOSES_DETAIL_ANSWER = "/answer";

    public static final String CONSOLE_BASE = "/api/console";
    public static final String CONSOLE_RELAY = "/relay";

    private ApiPaths() {
    }
}

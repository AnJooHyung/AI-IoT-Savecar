package com.savecar.backend.websocket;

/**
 * dashboard WATCH 안내 영역의 체크리스트 질문 1건이다.
 */
public record DiagnosisChecklistItemView(
        String id,
        String question
) {
}

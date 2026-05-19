package com.savecar.backend.gpt.client;

import com.savecar.backend.gpt.dto.GptGuidanceRequest;
import com.savecar.backend.gpt.dto.WatchGuidance;

/**
 * 외부 GPT 또는 stub 가이드 생성을 추상화한 client 인터페이스다.
 */
public interface GptClient {

    WatchGuidance requestWatchGuidance(GptGuidanceRequest request);
}

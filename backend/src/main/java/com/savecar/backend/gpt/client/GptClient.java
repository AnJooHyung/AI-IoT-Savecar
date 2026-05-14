package com.savecar.backend.gpt.client;

import com.savecar.backend.gpt.dto.GptGuidanceRequest;
import com.savecar.backend.gpt.dto.WatchGuidance;

public interface GptClient {

    WatchGuidance requestWatchGuidance(GptGuidanceRequest request);
}

package com.savecar.backend.gpt.client;

import com.savecar.backend.gpt.dto.GptGuidanceRequest;
import com.savecar.backend.gpt.dto.WatchGuidance;
import java.util.List;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnExpression("'${savecar.gpt.mode:stub}' != 'remote'")
public class StubGptClient implements GptClient {

    @Override
    public WatchGuidance requestWatchGuidance(GptGuidanceRequest request) {
        return new WatchGuidance(
                List.of(
                        "Check if the smell appears again during low-speed driving.",
                        "Confirm whether warning lights or unusual vibration are present."
                ),
                "A warning pattern was detected. Avoid hard acceleration until inspection is completed.",
                List.of(
                        "Reduce aggressive throttle input and continue short-distance driving only.",
                        "Inspect exhaust and intake related components at the next service point."
                ),
                "$120 - $350 estimated inspection and maintenance range",
                "The current snapshot shows an abnormal pattern that should be inspected soon."
        );
    }
}

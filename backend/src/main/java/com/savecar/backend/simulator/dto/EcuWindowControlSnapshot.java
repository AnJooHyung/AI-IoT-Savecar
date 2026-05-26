package com.savecar.backend.simulator.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/**
 * Driver input and gear state captured with each 1-second Track B sample.
 */
public record EcuWindowControlSnapshot(
        @NotBlank @Pattern(regexp = "P|R|N|D") String gear,
        @Min(0) @Max(100) Double throttle,
        @Min(0) @Max(100) Double brake
) {
}

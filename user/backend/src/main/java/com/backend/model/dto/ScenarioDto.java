package com.backend.model.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

// GET /api/simulation/scenario 响应体
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ScenarioDto {

    private String scenarioId;

    private String title;

    private String description;

    private String theme;

    private String personality;
}

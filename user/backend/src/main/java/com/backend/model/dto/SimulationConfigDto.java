package com.backend.model.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

// GET /api/simulation/config 返回：可选主题与性格
@Data
@NoArgsConstructor
@AllArgsConstructor
public class SimulationConfigDto {

    private List<String> themes;

    private List<String> personalities;
}

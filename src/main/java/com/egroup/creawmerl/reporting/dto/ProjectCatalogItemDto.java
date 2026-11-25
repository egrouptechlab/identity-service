package com.egroup.creawmerl.reporting.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ProjectCatalogItemDto {

    private Integer id;

    @JsonProperty("pillarId")
    private Integer pillarId;

    private String name;

    @JsonProperty("donorId")
    private Integer donorId;
}

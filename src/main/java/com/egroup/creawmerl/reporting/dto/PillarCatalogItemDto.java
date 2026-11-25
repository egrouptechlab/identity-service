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
public class PillarCatalogItemDto {

    private Integer id;
    private String name;

    @JsonProperty("leadUserId")
    private Integer leadUserId;
}

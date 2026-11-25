package com.egroup.creawmerl.platform.location.dto;

import java.util.List;

/** A county in the {@code /references} location tree. */
public record CountyNodeResponseDto(Integer id, String name, boolean active, List<SubCountyNodeResponseDto> subCounties) {
}

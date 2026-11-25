package com.egroup.creawmerl.platform.location.dto;

import java.util.List;

/** A sub-county in the {@code /references} location tree. */
public record SubCountyNodeResponseDto(Integer id, String name, boolean active, List<WardNodeResponseDto> wards) {
}

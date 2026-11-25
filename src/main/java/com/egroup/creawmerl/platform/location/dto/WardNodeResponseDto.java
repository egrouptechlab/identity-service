package com.egroup.creawmerl.platform.location.dto;

/** A ward in the {@code /references} location tree: what every location a client sends points to. */
public record WardNodeResponseDto(Integer id, String name, boolean active) {
}

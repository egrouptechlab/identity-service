package com.egroup.creawmerl.platform.location.dto;

/** Where a ward is, for rows that show their place: the ward's name and its county's id and name. */
public record WardPlaceDto(Integer wardId, String wardName, Integer countyId, String countyName) {
}

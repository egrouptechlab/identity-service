package com.egroup.creawmerl.platform.programmes.dto;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class GroupActivityDocumentDto {
    private final int id;
    private final String documentType;
    private final Integer pages;
    private final boolean deferred;
    private final String status;
}

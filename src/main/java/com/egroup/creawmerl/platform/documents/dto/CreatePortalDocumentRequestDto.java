package com.egroup.creawmerl.platform.documents.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class CreatePortalDocumentRequestDto {
    @NotBlank
    @Size(max = 40)
    private String ownerType;

    @NotNull
    @Positive
    private Integer ownerId;

    @Positive
    private Integer participantId;

    @NotBlank
    @Size(max = 60)
    private String documentType;

    @NotBlank
    @Size(max = 500)
    private String fileUrl;

    @Positive
    private Integer pageCount;
}

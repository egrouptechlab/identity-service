package com.egroup.creawmerl.platform.documents.dto;

import com.egroup.creawmerl.platform.documents.model.DocumentOwnerType;

/**
 * The record a document belongs to, as the owning module passes it: its logical table and row, and
 * the participant when there is one, so the document's {@code participant_id} is always set.
 */
public record DocumentOwnerDto(DocumentOwnerType ownerType, int ownerId, Integer participantId) {
}

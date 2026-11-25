package com.egroup.creawmerl.platform.documents.repository;

import com.egroup.creawmerl.platform.documents.model.Document;
import com.egroup.creawmerl.platform.documents.model.DocumentOwnerType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

/** Queries over {@code document}; soft-deleted rows are always left out. */
public interface DocumentRepository extends JpaRepository<Document, Integer> {

    /** One record's documents, oldest first. */
    List<Document> findByOwnerTypeAndOwnerIdAndDeletedFalseOrderById(DocumentOwnerType ownerType, int ownerId);

    /** The documents of several records of one type, oldest first, for a page of records. */
    List<Document> findByOwnerTypeAndOwnerIdInAndDeletedFalseOrderById(DocumentOwnerType ownerType, Collection<Integer> ownerIds);

    /** Every document of a participant, across all the records they own. */
    List<Document> findByParticipantIdAndDeletedFalse(int participantId);
}

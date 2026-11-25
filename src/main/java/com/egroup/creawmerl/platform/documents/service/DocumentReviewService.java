package com.egroup.creawmerl.platform.documents.service;

import com.egroup.creawmerl.platform.security.CurrentUser;
import com.egroup.creawmerl.platform.documents.dto.DocumentResponseDto;
import com.egroup.creawmerl.platform.documents.dto.DocumentReviewRequestDto;
import com.egroup.creawmerl.platform.documents.mapper.DocumentMapper;
import com.egroup.creawmerl.platform.documents.model.VerificationStatus;
import com.egroup.creawmerl.platform.documents.repository.DocumentRepository;
import com.egroup.creawmerl.platform.audit.write.Auditable;
import com.egroup.creawmerl.shared.exception.NotFoundException;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.shared.util.UserMessages;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;

@Slf4j
@Service
@RequiredArgsConstructor
public class DocumentReviewService {

    private final DocumentRepository documents;
    private final DocumentMapper mapper;
    private final Clock clock;

    @Auditable(payloadIndex = 2)
    @Transactional
    public DocumentResponseDto reviewDocument(final Integer id, final Integer pillarId, final DocumentReviewRequestDto request) {
        var document = documents.findById(id).filter(row -> !row.isDeleted())
                .orElseThrow(() -> new NotFoundException(UserMessages.NOT_FOUND));
        if (document.getVerificationStatus() != VerificationStatus.UPLOADED
                || (request.verificationStatus() != VerificationStatus.VERIFIED
                    && request.verificationStatus() != VerificationStatus.REJECTED)) {
            throw ValidationException.field("verificationStatus", UserMessages.NOT_AN_ALLOWED_VALUE);
        }
        document.setVerificationStatus(request.verificationStatus());
        document.setVerifiedBy(CurrentUser.requireId());
        document.setVerifiedAt(clock.instant());
        log.info("[DOCUMENT][Review] document reviewed: documentId={}, ownerType={}, ownerId={}, verificationStatus={}", id, document.getOwnerType(), document.getOwnerId(), request.verificationStatus());
        return mapper.toDto(documents.saveAndFlush(document));
    }
}

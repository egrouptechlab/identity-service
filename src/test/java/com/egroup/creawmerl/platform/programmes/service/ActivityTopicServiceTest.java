package com.egroup.creawmerl.platform.programmes.service;

import com.egroup.creawmerl.platform.programmes.dto.CreateActivityTopicDto;
import com.egroup.creawmerl.platform.programmes.dto.UpdateActivityTopicDto;
import com.egroup.creawmerl.platform.programmes.mapper.ActivityTopicMapper;
import com.egroup.creawmerl.platform.programmes.repository.ActivityTopicRepository;
import com.egroup.creawmerl.platform.programmes.repository.ActivityTypeRepository;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.shared.model.RecordStatus;
import com.egroup.creawmerl.support.LookupRows;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;

import java.util.List;
import java.util.Optional;

import static com.egroup.creawmerl.support.LookupRows.activityType;
import static com.egroup.creawmerl.support.LookupRows.retired;
import static com.egroup.creawmerl.support.LookupRows.topic;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("ActivityTopicService: /activity-topics")
class ActivityTopicServiceTest {

    @Mock
    private ActivityTopicRepository activityTopicRepository;
    @Mock
    private ActivityTypeRepository activityTypeRepository;
    @Spy
    private ActivityTopicMapper activityTopicMapper;
    @InjectMocks
    private ActivityTopicService service;

    @Test
    @DisplayName("a topic needs an active activity type, and can't be reactivated under an inactive one")
    void parentRules() {
        when(activityTypeRepository.findById(4)).thenReturn(Optional.of(retired(activityType(4, 3, "DIALOGUE", "Dialogue"))));

        assertThatThrownBy(() -> service.createActivityTopic(new CreateActivityTopicDto(4, "Consent", null, 1)))
                .isInstanceOfSatisfying(ValidationException.class, e -> assertThat(e.getErrors().getFirst().field()).isEqualTo("activity_type_id"));

        when(activityTopicRepository.findById(11)).thenReturn(Optional.of(retired(topic(11, 4, "CONSENT", "Consent", 1))));
        assertThatThrownBy(() -> service.updateActivityTopic(11, UpdateActivityTopicDto.builder()
                .status(RecordStatus.ACTIVE)
                .build()))
                .isInstanceOf(ValidationException.class).hasMessageContaining("activity type is not active");
    }

    @Test
    @DisplayName("an update returns the activity type's name and keeps the code when the sequence changes")
    void update() {
        when(activityTypeRepository.findById(4)).thenReturn(Optional.of(activityType(4, 3, "HEALTH_TALK", "Health talk")));
        when(activityTopicRepository.findById(11)).thenReturn(Optional.of(topic(11, 4, "MENSTRUAL_HEALTH", "Menstrual health", 1)));

        var updated = service.updateActivityTopic(11, UpdateActivityTopicDto.builder()
                .activityTypeId(4)
                .sequenceNo(3)
                .build());
        assertThat(updated.getSequenceNo()).isEqualTo(3);
        assertThat(updated.getCode()).isEqualTo("MENSTRUAL_HEALTH");
        assertThat(updated.getActivityTypeName()).isEqualTo("Health talk");
    }

    @Test
    @DisplayName("the list carries the activity type's name, retired or not")
    void listNames() {
        when(activityTopicRepository.findWithFilters(any(), any())).thenReturn(new PageImpl<>(List.of(topic(11, 4, "CONSENT", "Consent", 1))));
        when(activityTypeRepository.findAllById(List.of(4))).thenReturn(List.of(retired(activityType(4, 3, "HEALTH_TALK", "Health talk"))));

        assertThat(service.listActivityTopics(LookupRows.filters()).items().getFirst().getActivityTypeName()).isEqualTo("Health talk");
    }

    @Test
    @DisplayName("options keep their sequence as their order and point to their activity type by id")
    void options() {
        when(activityTopicRepository.findByDeletedFalseOrderBySequenceNoAscIdAsc()).thenReturn(List.of(topic(11, 4, "MENSTRUAL_HEALTH", "Menstrual health", 2)));

        var option = service.listOptions().getFirst();

        assertThat(option.getOrder()).isEqualTo(2);
        assertThat(option.getParentId()).isEqualTo(4);
    }
}

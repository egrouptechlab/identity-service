package com.egroup.creawmerl.platform.programmes.service;

import com.egroup.creawmerl.platform.pillar.service.PillarService;
import com.egroup.creawmerl.platform.programmes.dto.ActivityTypeResponseDto;
import com.egroup.creawmerl.platform.programmes.dto.CreateActivityTypeDto;
import com.egroup.creawmerl.platform.programmes.dto.UpdateActivityTypeDto;
import com.egroup.creawmerl.platform.programmes.mapper.ActivityTypeMapper;
import com.egroup.creawmerl.platform.programmes.repository.ActivityTypeRepository;
import com.egroup.creawmerl.shared.exception.ErrorCode;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.shared.model.RecordStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;
import java.util.Optional;

import static com.egroup.creawmerl.support.LookupRows.activityType;
import static com.egroup.creawmerl.support.LookupRows.retired;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("ActivityTypeService: /activity-types")
class ActivityTypeServiceTest {

    @Mock
    private ActivityTypeRepository activityTypeRepository;
    @Mock
    private PillarService pillarService;
    @Spy
    private ActivityTypeMapper activityTypeMapper;
    @InjectMocks
    private ActivityTypeService service;

    @Test
    @DisplayName("an activity type needs an active pillar; its name and code are unique within the pillar")
    void createActivityType() {
        when(pillarService.isActive(3)).thenReturn(true);
        when(pillarService.findNamesById()).thenReturn(Map.of(3, "SRHR pillar"));
        when(activityTypeRepository.existsByPillarIdAndCode(eq(3), anyString())).thenAnswer(call -> "HEALTH_TALK".equals(call.getArgument(1)));

        ActivityTypeResponseDto created = service.createActivityType(new CreateActivityTypeDto("Health talk", 3, null));
        assertThat(created.getCode()).isEqualTo("HEALTH_TALK_2");
        assertThat(created.getPillarName()).isEqualTo("SRHR pillar");

        when(activityTypeRepository.findByPillarIdAndNameIgnoreCase(3, "Dialogue")).thenReturn(Optional.of(activityType(4, 3, "DIALOGUE", "dialogue")));
        assertThatThrownBy(() -> service.createActivityType(new CreateActivityTypeDto("Dialogue", 3, null)))
                .isInstanceOfSatisfying(ValidationException.class, e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.DUPLICATE));
    }

    @Test
    @DisplayName("the pillar is fixed, and it can't be reactivated under an inactive pillar")
    void rules() {
        when(activityTypeRepository.findById(4)).thenAnswer(call -> Optional.of(retired(activityType(4, 3, "DIALOGUE", "Dialogue"))));
        when(pillarService.isActive(3)).thenReturn(false);

        assertThatThrownBy(() -> service.updateActivityType(4, new UpdateActivityTypeDto(null, 1, null, null, null)))
                .isInstanceOf(ValidationException.class);
        assertThatThrownBy(() -> service.updateActivityType(4, new UpdateActivityTypeDto(null, null, null, RecordStatus.ACTIVE, null)))
                .isInstanceOf(ValidationException.class).hasMessageContaining("pillar is not active");
        verify(activityTypeRepository, never()).saveAndFlush(any());
    }
}

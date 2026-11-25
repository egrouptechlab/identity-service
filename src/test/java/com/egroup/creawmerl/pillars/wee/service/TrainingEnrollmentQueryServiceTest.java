package com.egroup.creawmerl.pillars.wee.service;

import com.egroup.creawmerl.pillars.wee.dto.RecentTrainingDto;
import com.egroup.creawmerl.pillars.wee.mapper.TrainingEnrollmentMapper;
import com.egroup.creawmerl.pillars.wee.model.TrainingEnrollment;
import com.egroup.creawmerl.pillars.wee.repository.TrainingEnrollmentRepository;
import com.egroup.creawmerl.shared.model.RecordStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("TrainingEnrollmentQueryService: a participant's recent skills trainings, for rating over the channels")
class TrainingEnrollmentQueryServiceTest {

    private static final int ENROLMENT = 52;
    private static final LocalDate SINCE = LocalDate.of(2026, 9, 9);

    @Mock
    private TrainingEnrollmentRepository enrollmentRepository;
    @Spy
    private TrainingEnrollmentMapper enrollmentMapper;
    @InjectMocks
    private TrainingEnrollmentQueryService service;

    private static TrainingEnrollment placement(final int id, final String status, final LocalDate completed) {
        TrainingEnrollment placement = new TrainingEnrollment();
        placement.setId(id);
        placement.setEnrollmentId(ENROLMENT);
        placement.setCourseName("Tailoring");
        placement.setStartDate(LocalDate.of(2026, 6, 1));
        placement.setTrainingStatus(status);
        placement.setCompletionDate(completed);
        return placement;
    }

    @Test
    @DisplayName("ongoing trainings and ones completed within the window are listed; older, dropped and inactive ones aren't")
    void recent() {
        TrainingEnrollment inactive = placement(5, "ongoing", null);
        inactive.setStatus(RecordStatus.INACTIVE.name());
        TrainingEnrollment unnamed = placement(6, "ongoing", null);
        unnamed.setCourseName(null);
        unnamed.setInstitutionName("Mama Fua Workshop");
        when(enrollmentRepository.findByEnrollmentIdAndDeletedFalseOrderByIdDesc(ENROLMENT)).thenReturn(List.of(
                placement(1, "ongoing", null), placement(2, "completed", SINCE), placement(3, "completed", SINCE.minusDays(1)),
                placement(4, "dropped", SINCE.plusDays(3)), inactive, unnamed));

        List<RecentTrainingDto> trainings = service.findRecentTrainings(List.of(ENROLMENT), SINCE);

        assertThat(trainings).extracting("id", "enrollmentId", "courseName", "startDate", "trainingStatus").containsExactlyInAnyOrder(
                tuple(1, ENROLMENT, "Tailoring", LocalDate.of(2026, 6, 1), "ongoing"),
                tuple(2, ENROLMENT, "Tailoring", LocalDate.of(2026, 6, 1), "completed"),
                tuple(6, ENROLMENT, "Mama Fua Workshop", LocalDate.of(2026, 6, 1), "ongoing"));
    }
}

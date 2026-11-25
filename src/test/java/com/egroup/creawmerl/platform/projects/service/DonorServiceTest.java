package com.egroup.creawmerl.platform.projects.service;

import com.egroup.creawmerl.platform.projects.dto.CreateDonorDto;
import com.egroup.creawmerl.platform.projects.dto.UpdateDonorDto;
import com.egroup.creawmerl.platform.projects.mapper.DonorMapper;
import com.egroup.creawmerl.platform.projects.model.Donor;
import com.egroup.creawmerl.platform.projects.repository.DonorRepository;
import com.egroup.creawmerl.platform.projects.repository.ProjectRepository;
import com.egroup.creawmerl.platform.usermanagement.service.access.PermissionEvaluator;
import com.egroup.creawmerl.shared.exception.ErrorCode;
import com.egroup.creawmerl.shared.exception.NotFoundException;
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

import static com.egroup.creawmerl.support.LookupRows.donor;
import static com.egroup.creawmerl.support.LookupRows.filters;
import static com.egroup.creawmerl.support.LookupRows.retired;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("DonorService: /donors")
class DonorServiceTest {

    @Mock
    private DonorRepository donorRepository;
    @Mock private ProjectRepository projectRepository;
    @Mock private PermissionEvaluator permissions;
    @Spy
    private DonorMapper donorMapper;
    @InjectMocks
    private DonorService service;

    @Test
    @DisplayName("a donor's name and notes are trimmed, and it can be read back and listed")
    void createAndRead() {
        when(donorRepository.saveAndFlush(any())).thenAnswer(call -> {
            Donor saved = call.getArgument(0);
            saved.setId(8);
            return saved;
        });

        var created = service.createDonor(new CreateDonorDto("  Acme  ", "  donor note  "));

        assertThat(created.getName()).isEqualTo("Acme");
        assertThat(created.getNotes()).isEqualTo("donor note");
        var acme = donor(8, "Acme");
        when(donorRepository.findById(8)).thenReturn(Optional.of(acme));
        assertThat(service.getDonor(8).getId()).isEqualTo(8);
        when(donorRepository.findWithFilters(any(), any())).thenReturn(new PageImpl<>(List.of(acme)));
        assertThat(service.listDonors(filters()).items()).hasSize(1);
    }

    @Test
    @DisplayName("a donor name held by a retired donor → 422 DUPLICATE \"Lookup name already exists.\"")
    void duplicateDonor() {
        when(donorRepository.findByNameIgnoreCase("FORD foundation")).thenReturn(Optional.of(retired(donor(1, "Ford Foundation"))));

        assertThatThrownBy(() -> service.createDonor(new CreateDonorDto("FORD foundation", null)))
                .isInstanceOfSatisfying(ValidationException.class, e -> {
                    assertThat(e.getErrorCode()).isEqualTo(ErrorCode.DUPLICATE);
                    assertThat(e.getMessage()).isEqualTo("Lookup name already exists.");
                });
        verify(donorRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("PATCH: null leaves a field, and an empty string clears an optional one; delete soft-deletes")
    void patchSemantics() {
        var ford = donor(1, "Ford Foundation");
        ford.setNotes("Core funder");
        when(donorRepository.findById(1)).thenReturn(Optional.of(ford));

        var updated = service.updateDonor(1, new UpdateDonorDto(null, "", null, null));

        assertThat(updated.getName()).isEqualTo("Ford Foundation");
        assertThat(updated.getNotes()).isNull();
        assertThat(service.updateDonor(1, new UpdateDonorDto("Ford Group", null, null, null)).getName()).isEqualTo("Ford Group");
        assertThat(service.updateDonor(1, new UpdateDonorDto(null, null, RecordStatus.INACTIVE, "Retired")).getStatus()).isEqualTo("INACTIVE");
        assertThat(service.deleteDonor(1).isDeleted()).isTrue();
        assertThatThrownBy(() -> service.getDonor(1)).isInstanceOf(NotFoundException.class);
    }

    @Test
    @DisplayName("a donor used by a project can't be deleted")
    void donorInUse() {
        when(projectRepository.existsByDonorIdAndDeletedFalse(8)).thenReturn(true);

        assertThatThrownBy(() -> service.deleteDonor(8)).isInstanceOf(ValidationException.class);
        verify(donorRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("options have no code; a retired donor is listed with active: false")
    void options() {
        when(donorRepository.findByDeletedFalseOrderByName()).thenReturn(List.of(retired(donor(3, "Ford Foundation"))));

        var option = service.listOptions().getFirst();

        assertThat(option.getCode()).isNull();
        assertThat(option.getOrder()).isEqualTo(1);
        assertThat(option.isActive()).isFalse();
    }
}

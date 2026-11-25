package com.egroup.creawmerl.platform.usermanagement.service.user;

import com.egroup.creawmerl.platform.usermanagement.dto.StaffMemberDto;
import com.egroup.creawmerl.platform.usermanagement.mapper.UserMapper;
import com.egroup.creawmerl.platform.usermanagement.model.StaffServiceCode;
import com.egroup.creawmerl.platform.usermanagement.model.User;
import com.egroup.creawmerl.platform.usermanagement.repository.UserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static com.egroup.creawmerl.platform.usermanagement.AccessRows.user;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("UserDirectoryService: staff who can be assigned to a record")
class UserDirectoryServiceTest {

    @Mock
    private UserRepository userRepository;
    @Spy
    private UserMapper userMapper;
    @InjectMocks
    private UserDirectoryService service;

    private static User staff(final int id, final String first, final String title) {
        User user = user(id, "user" + id);
        user.setFirstName(first);
        user.setTitle(title);
        return user;
    }

    @Test
    @DisplayName("eligible service providers come by name and title; search becomes a lower-case LIKE pattern")
    void serviceProviders() {
        List<StaffServiceCode> roles = List.of(StaffServiceCode.FACILITATION, StaffServiceCode.TRAINING);
        when(userRepository.findActiveServiceProviders(roles, 1, "%mercy%")).thenReturn(List.of(staff(2, "Zawadi", null), staff(1, "Mercy", "Psychosocial counsellor")));

        List<StaffMemberDto> staff = service.listActiveServiceProviders(roles, 1, " Mercy ");

        assertThat(staff).extracting(StaffMemberDto::name).containsExactly("Mercy Last", "Zawadi Last");
        assertThat(staff.getFirst().title()).isEqualTo("Psychosocial counsellor");
    }

    @Test
    @DisplayName("no search means no pattern")
    void noSearch() {
        when(userRepository.findActiveServiceProviders(List.of(StaffServiceCode.COUNSELLING), 1, null)).thenReturn(List.of(staff(5, "Faith", null)));

        assertThat(service.listActiveServiceProviders(List.of(StaffServiceCode.COUNSELLING), 1, " ")).extracting(StaffMemberDto::id).containsExactly(5);
    }
}

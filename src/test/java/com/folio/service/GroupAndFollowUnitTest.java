package com.folio.service;

import com.folio.model.FollowStatus;
import com.folio.model.StudyGroup;
import com.folio.model.User;
import com.folio.model.UserFollow;
import com.folio.repository.GroupMemberRepository;
import com.folio.repository.StudyGroupRepository;
import com.folio.repository.UserFollowRepository;
import com.folio.repository.UserRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@Tag("unit")
@ExtendWith(MockitoExtension.class)
class GroupAndFollowUnitTest {

    @Mock
    private UserFollowRepository userFollowRepository;

    @Mock
    private StudyGroupRepository studyGroupRepository;

    @Mock
    private GroupMemberRepository groupMemberRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private FollowService followService;

    @InjectMocks
    private GroupService groupService;

    private User user(Long id, String username, boolean privateAccount) {
        User u = new User(username, username, "hash");
        ReflectionTestUtils.setField(u, "id", id);
        u.setPrivateAccount(privateAccount);
        return u;
    }

    @Test
    void followRejectsFollowingYourself() {
        User alice = user(1L, "alice", false);

        IllegalArgumentException ex = assertThrows(
                IllegalArgumentException.class,
                () -> followService.followOrRequest(alice, alice)
        );

        assertEquals("Kendinizi takip edemezsiniz.", ex.getMessage());
    }

    @Test
    void followPublicAccountIsImmediatelyAccepted() {
        User alice = user(1L, "alice", false);
        User bob = user(2L, "bob", false);
        when(userFollowRepository.findByFollowerIdAndFollowingId(1L, 2L)).thenReturn(Optional.empty());
        when(userFollowRepository.save(any(UserFollow.class))).thenAnswer(inv -> inv.getArgument(0));

        FollowStatus status = followService.followOrRequest(alice, bob);

        assertEquals(FollowStatus.ACCEPTED, status);
    }

    @Test
    void followPrivateAccountCreatesPendingRequest() {
        User alice = user(1L, "alice", false);
        User selin = user(3L, "selin", true);
        when(userFollowRepository.findByFollowerIdAndFollowingId(1L, 3L)).thenReturn(Optional.empty());
        when(userFollowRepository.save(any(UserFollow.class))).thenAnswer(inv -> inv.getArgument(0));

        FollowStatus status = followService.followOrRequest(alice, selin);

        assertEquals(FollowStatus.PENDING, status);
    }

    @Test
    void createGroupAddsOwnerAsMember() {
        User alice = user(1L, "alice", false);
        when(studyGroupRepository.save(any(StudyGroup.class))).thenAnswer(inv -> {
            StudyGroup g = inv.getArgument(0);
            ReflectionTestUtils.setField(g, "id", 10L);
            return g;
        });

        StudyGroup created = groupService.createGroup(alice, "Yazılım Ekibi", "Proje çalışma grubu");

        assertEquals("Yazılım Ekibi", created.getName());
        verify(groupMemberRepository).save(any());
    }

    @Test
    void createGroupRejectsTooShortName() {
        User alice = user(1L, "alice", false);

        assertThrows(IllegalArgumentException.class, () -> groupService.createGroup(alice, "A", ""));
    }
}

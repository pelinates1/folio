package com.folio.service;

import com.folio.model.GroupMember;
import com.folio.model.StudyGroup;
import com.folio.model.User;
import com.folio.repository.GroupMemberRepository;
import com.folio.repository.StudyGroupRepository;
import com.folio.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.Objects;

@Service
public class GroupService {

    private final StudyGroupRepository studyGroupRepository;
    private final GroupMemberRepository groupMemberRepository;
    private final UserRepository userRepository;

    public GroupService(
            StudyGroupRepository studyGroupRepository,
            GroupMemberRepository groupMemberRepository,
            UserRepository userRepository
    ) {
        this.studyGroupRepository = studyGroupRepository;
        this.groupMemberRepository = groupMemberRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public StudyGroup createGroup(User owner, String name, String description) {
        String cleanName = name == null ? "" : name.trim();
        if (cleanName.length() < 2 || cleanName.length() > 80) {
            throw new IllegalArgumentException("Grup adı 2-80 karakter arasında olmalıdır.");
        }
        String cleanDesc = description == null ? "" : description.trim();
        StudyGroup group = studyGroupRepository.save(new StudyGroup(cleanName, cleanDesc, owner));
        groupMemberRepository.save(new GroupMember(group, owner, "OWNER"));
        return group;
    }

    @Transactional
    public void addMemberByUsername(Long groupId, User requester, String memberUsername) {
        StudyGroup group = studyGroupRepository.findById(groupId)
                .orElseThrow(() -> new IllegalArgumentException("Çalışma grubu bulunamadı."));
        if (!Objects.equals(group.getOwner().getId(), requester.getId())) {
            throw new IllegalArgumentException("Gruba sadece grup kurucusu üye ekleyebilir.");
        }
        String canonical = memberUsername == null ? "" : memberUsername.trim().toLowerCase(Locale.ROOT);
        if (canonical.startsWith("@")) {
            canonical = canonical.substring(1);
        }
        User member = userRepository.findByUsernameLower(canonical)
                .orElseThrow(() -> new IllegalArgumentException("Bu kullanıcı adına sahip üye bulunamadı."));
        if (groupMemberRepository.existsByGroupIdAndUserId(groupId, member.getId())) {
            throw new IllegalArgumentException("Bu kullanıcı zaten grupta.");
        }
        groupMemberRepository.save(new GroupMember(group, member, "MEMBER"));
    }

    @Transactional(readOnly = true)
    public List<StudyGroup> getGroupsForUser(User user) {
        return groupMemberRepository.findByUserIdWithGroup(user.getId())
                .stream()
                .map(GroupMember::getGroup)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<GroupMember> getMembers(Long groupId) {
        return groupMemberRepository.findByGroupIdWithUser(groupId);
    }

    @Transactional(readOnly = true)
    public boolean isMember(Long groupId, Long userId) {
        return groupMemberRepository.existsByGroupIdAndUserId(groupId, userId);
    }
}

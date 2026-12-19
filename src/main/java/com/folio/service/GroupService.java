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
        return createGroupWithMembers(owner, name, description, List.of());
    }

    @Transactional
    public StudyGroup createGroupWithMembers(User owner, String name, String description, List<String> rawMemberInputs) {
        String cleanName = name == null ? "" : name.trim();
        if (cleanName.length() < 2 || cleanName.length() > 80) {
            throw new IllegalArgumentException("Grup adı 2-80 karakter arasında olmalıdır.");
        }
        String cleanDesc = description == null ? "" : description.trim();

        java.util.List<User> resolvedMembers = resolveUsersFromInputs(rawMemberInputs);
        java.util.Set<Long> targetMemberIds = new java.util.HashSet<>();
        targetMemberIds.add(owner.getId());
        for (User u : resolvedMembers) {
            targetMemberIds.add(u.getId());
        }

        for (StudyGroup existing : getGroupsForUser(owner)) {
            if (existing.getName() != null && existing.getName().trim().equalsIgnoreCase(cleanName)) {
                java.util.Set<Long> existingMemberIds = groupMemberRepository.findByGroupIdWithUser(existing.getId())
                        .stream()
                        .map(m -> m.getUser().getId())
                        .collect(java.util.stream.Collectors.toSet());
                if (existingMemberIds.equals(targetMemberIds)) {
                    throw new IllegalArgumentException("Aynı isim ve aynı üyelerle zaten bir çalışma grubunuz var.");
                }
            }
        }

        StudyGroup group = studyGroupRepository.save(new StudyGroup(cleanName, cleanDesc, owner));
        groupMemberRepository.save(new GroupMember(group, owner, "OWNER"));
        for (User member : resolvedMembers) {
            if (!Objects.equals(member.getId(), owner.getId())
                    && !groupMemberRepository.existsByGroupIdAndUserId(group.getId(), member.getId())) {
                groupMemberRepository.save(new GroupMember(group, member, "MEMBER"));
            }
        }
        return group;
    }

    private java.util.List<User> resolveUsersFromInputs(List<String> rawInputs) {
        if (rawInputs == null || rawInputs.isEmpty()) {
            return List.of();
        }
        java.util.LinkedHashSet<String> canonicalNames = new java.util.LinkedHashSet<>();
        for (String raw : rawInputs) {
            if (raw == null || raw.isBlank()) continue;
            for (String token : raw.split("[,;\\s]+")) {
                String clean = token.trim().toLowerCase(Locale.ROOT);
                if (clean.startsWith("@")) {
                    clean = clean.substring(1);
                }
                if (!clean.isEmpty()) {
                    canonicalNames.add(clean);
                }
            }
        }
        java.util.List<User> users = new java.util.ArrayList<>();
        for (String canonical : canonicalNames) {
            User member = userRepository.findByUsernameLower(canonical)
                    .orElseThrow(() -> new IllegalArgumentException("'" + canonical + "' kullanıcı adına sahip üye bulunamadı."));
            users.add(member);
        }
        return users;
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

    @Transactional
    public int addMembersByUsernames(Long groupId, User requester, List<String> rawInputs) {
        StudyGroup group = studyGroupRepository.findById(groupId)
                .orElseThrow(() -> new IllegalArgumentException("Çalışma grubu bulunamadı."));
        if (!Objects.equals(group.getOwner().getId(), requester.getId())) {
            throw new IllegalArgumentException("Gruba sadece grup kurucusu üye ekleyebilir.");
        }
        if (rawInputs == null || rawInputs.isEmpty()) {
            return 0;
        }
        java.util.LinkedHashSet<String> canonicalNames = new java.util.LinkedHashSet<>();
        for (String raw : rawInputs) {
            if (raw == null || raw.isBlank()) continue;
            for (String token : raw.split("[,;\\s]+")) {
                String clean = token.trim().toLowerCase(Locale.ROOT);
                if (clean.startsWith("@")) {
                    clean = clean.substring(1);
                }
                if (!clean.isEmpty()) {
                    canonicalNames.add(clean);
                }
            }
        }
        if (canonicalNames.isEmpty()) {
            throw new IllegalArgumentException("Lütfen en az bir kullanıcı adı seçin veya yazın.");
        }
        int added = 0;
        for (String canonical : canonicalNames) {
            User member = userRepository.findByUsernameLower(canonical)
                    .orElseThrow(() -> new IllegalArgumentException("'" + canonical + "' kullanıcı adına sahip üye bulunamadı."));
            if (!groupMemberRepository.existsByGroupIdAndUserId(groupId, member.getId())) {
                groupMemberRepository.save(new GroupMember(group, member, "MEMBER"));
                added++;
            }
        }
        if (added == 0) {
            throw new IllegalArgumentException("Seçilen kullanıcılar zaten grupta.");
        }
        return added;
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

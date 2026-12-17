package com.folio.service;

import com.folio.model.FollowStatus;
import com.folio.model.User;
import com.folio.model.UserFollow;
import com.folio.repository.UserFollowRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

@Service
public class FollowService {

    private final UserFollowRepository userFollowRepository;

    public FollowService(UserFollowRepository userFollowRepository) {
        this.userFollowRepository = userFollowRepository;
    }

    @Transactional
    public FollowStatus followOrRequest(User follower, User target) {
        if (Objects.equals(follower.getId(), target.getId())) {
            throw new IllegalArgumentException("Kendinizi takip edemezsiniz.");
        }
        UserFollow existing = userFollowRepository.findByFollowerIdAndFollowingId(follower.getId(), target.getId())
                .orElse(null);
        if (existing != null) {
            return existing.getStatus();
        }
        FollowStatus status = target.isPrivateAccount() ? FollowStatus.PENDING : FollowStatus.ACCEPTED;
        userFollowRepository.save(new UserFollow(follower, target, status));
        return status;
    }

    @Transactional
    public void unfollowOrCancel(User follower, User target) {
        userFollowRepository.findByFollowerIdAndFollowingId(follower.getId(), target.getId())
                .ifPresent(userFollowRepository::delete);
    }

    @Transactional
    public void acceptRequest(Long requestId, User currentUser) {
        UserFollow request = userFollowRepository.findById(requestId)
                .orElseThrow(() -> new IllegalArgumentException("Takip isteği bulunamadı."));
        if (!Objects.equals(request.getFollowing().getId(), currentUser.getId())) {
            throw new IllegalArgumentException("Bu takip isteğini onaylama yetkiniz yok.");
        }
        request.setStatus(FollowStatus.ACCEPTED);
        userFollowRepository.save(request);
    }

    @Transactional
    public void rejectRequest(Long requestId, User currentUser) {
        UserFollow request = userFollowRepository.findById(requestId)
                .orElseThrow(() -> new IllegalArgumentException("Takip isteği bulunamadı."));
        if (!Objects.equals(request.getFollowing().getId(), currentUser.getId())) {
            throw new IllegalArgumentException("Bu takip isteğini reddetme yetkiniz yok.");
        }
        userFollowRepository.delete(request);
    }

    @Transactional(readOnly = true)
    public List<UserFollow> getPendingRequestsFor(User user) {
        return userFollowRepository.findByFollowingIdAndStatusWithUsers(user.getId(), FollowStatus.PENDING);
    }

    @Transactional(readOnly = true)
    public Map<Long, FollowStatus> getFollowStatusMap(User follower) {
        Map<Long, FollowStatus> map = new HashMap<>();
        for (UserFollow uf : userFollowRepository.findAllByFollowerIdWithFollowing(follower.getId())) {
            map.put(uf.getFollowing().getId(), uf.getStatus());
        }
        return map;
    }

    @Transactional(readOnly = true)
    public Set<Long> getAcceptedFollowingIds(User follower) {
        Set<Long> ids = new HashSet<>();
        for (UserFollow uf : userFollowRepository.findAllByFollowerIdWithFollowing(follower.getId())) {
            if (uf.getStatus() == FollowStatus.ACCEPTED) {
                ids.add(uf.getFollowing().getId());
            }
        }
        return ids;
    }

    @Transactional(readOnly = true)
    public boolean isAcceptedFollower(Long followerId, Long followingId) {
        return userFollowRepository.existsByFollowerIdAndFollowingIdAndStatus(
                followerId, followingId, FollowStatus.ACCEPTED
        );
    }

    @Transactional(readOnly = true)
    public long countFollowers(Long userId) {
        return userFollowRepository.countByFollowingIdAndStatus(userId, FollowStatus.ACCEPTED);
    }

    @Transactional(readOnly = true)
    public long countFollowing(Long userId) {
        return userFollowRepository.countByFollowerIdAndStatus(userId, FollowStatus.ACCEPTED);
    }
}

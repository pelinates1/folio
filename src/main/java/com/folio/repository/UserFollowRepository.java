package com.folio.repository;

import com.folio.model.FollowStatus;
import com.folio.model.UserFollow;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface UserFollowRepository extends JpaRepository<UserFollow, Long> {

    Optional<UserFollow> findByFollowerIdAndFollowingId(Long followerId, Long followingId);

    boolean existsByFollowerIdAndFollowingIdAndStatus(Long followerId, Long followingId, FollowStatus status);

    @Query("SELECT uf FROM UserFollow uf JOIN FETCH uf.follower JOIN FETCH uf.following WHERE uf.following.id = :userId AND uf.status = :status ORDER BY uf.createdAt DESC")
    List<UserFollow> findByFollowingIdAndStatusWithUsers(@Param("userId") Long userId, @Param("status") FollowStatus status);

    @Query("SELECT uf FROM UserFollow uf JOIN FETCH uf.following WHERE uf.follower.id = :userId")
    List<UserFollow> findAllByFollowerIdWithFollowing(@Param("userId") Long userId);

    long countByFollowingIdAndStatus(Long followingId, FollowStatus status);

    long countByFollowerIdAndStatus(Long followerId, FollowStatus status);
}

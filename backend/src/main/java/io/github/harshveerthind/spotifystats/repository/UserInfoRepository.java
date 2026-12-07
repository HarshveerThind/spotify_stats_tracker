package io.github.harshveerthind.spotifystats.repository;

import io.github.harshveerthind.spotifystats.entity.UserInfo;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface UserInfoRepository extends JpaRepository<UserInfo, String> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from UserInfo u where u.userId = :userId")
    Optional<UserInfo> findByIdForUpdate(@Param("userId") String userId);
}

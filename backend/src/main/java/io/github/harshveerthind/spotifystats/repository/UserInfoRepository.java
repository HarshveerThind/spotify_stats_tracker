package io.github.harshveerthind.spotifystats.repository;

import io.github.harshveerthind.spotifystats.entity.UserInfo;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserInfoRepository extends JpaRepository<UserInfo, String> {
}

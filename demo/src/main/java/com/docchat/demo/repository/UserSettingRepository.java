package com.docchat.demo.repository;

import com.docchat.demo.entity.User;
import com.docchat.demo.entity.UserSetting;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface UserSettingRepository extends JpaRepository<UserSetting, Long> {

    Optional<UserSetting> findByUser(User user);

    Optional<UserSetting> findByUserId(Long userId);
}

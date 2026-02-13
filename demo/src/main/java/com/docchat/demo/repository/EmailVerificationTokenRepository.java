package com.docchat.demo.repository;

import com.docchat.demo.entity.EmailVerificationToken;
import com.docchat.demo.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface EmailVerificationTokenRepository extends JpaRepository<EmailVerificationToken, Long> {

    Optional<EmailVerificationToken> findByToken(String token);

    void deleteAllByUser(User user);
}

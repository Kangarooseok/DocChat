package com.docchat.demo.repository;

import com.docchat.demo.entity.AccountRecoveryToken;
import com.docchat.demo.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface AccountRecoveryTokenRepository extends JpaRepository<AccountRecoveryToken, Long> {

    Optional<AccountRecoveryToken> findByToken(String token);

    void deleteAllByUserAndTokenType(User user, AccountRecoveryToken.TokenType tokenType);
}

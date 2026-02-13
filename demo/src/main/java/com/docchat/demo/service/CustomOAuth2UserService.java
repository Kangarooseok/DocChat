package com.docchat.demo.service;

import com.docchat.demo.entity.User;
import com.docchat.demo.repository.UserRepository;
import com.docchat.demo.security.CustomOAuth2User;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserRequest;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserService;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
public class CustomOAuth2UserService extends OidcUserService {

    private final UserRepository userRepository;

    @Override
    @Transactional
    public OidcUser loadUser(OidcUserRequest userRequest) throws OAuth2AuthenticationException {
        OidcUser oidcUser = super.loadUser(userRequest);

        String provider = userRequest.getClientRegistration().getRegistrationId().toUpperCase(); // "GOOGLE"
        String providerId = oidcUser.getSubject();
        String email = oidcUser.getEmail();
        String name = oidcUser.getFullName();

        log.info("OAuth2 로그인 시도: provider={}, email={}, name={}", provider, email, name);

        // 1. 이메일로 기존 사용자 조회
        Optional<User> existingUser = userRepository.findByEmail(email);
        User user;

        if (existingUser.isPresent()) {
            user = existingUser.get();

            if ("LOCAL".equals(user.getProvider())) {
                // 로컬 사용자 → Google 계정 연결
                user.updateProvider(provider, providerId);
                user.verifyEmail(); // Google 인증됐으므로 이메일 인증 처리
                userRepository.save(user);
                log.info("기존 로컬 사용자에 Google 계정 연결: username={}", user.getUsername());
            } else {
                log.info("기존 Google 사용자 로그인: username={}", user.getUsername());
            }
        } else {
            // 2. 신규 사용자 생성
            String username = generateUniqueUsername(email);
            user = User.builder()
                    .username(username)
                    .email(email)
                    .emailVerified(true) // Google 인증됐으므로 이메일 인증 완료
                    .provider(provider)
                    .providerId(providerId)
                    .build();
            userRepository.save(user);
            log.info("신규 Google 사용자 생성: username={}", username);
        }

        // CustomOAuth2User로 래핑하여 getName()이 DocChat username을 반환하도록 함
        return new CustomOAuth2User(oidcUser, user.getUsername());
    }

    /**
     * 이메일 앞부분을 기반으로 고유한 username 생성
     */
    private String generateUniqueUsername(String email) {
        String baseUsername = email.split("@")[0]
                .replaceAll("[^a-zA-Z0-9_]", ""); // 영문, 숫자, _ 만 허용

        if (baseUsername.length() < 3) {
            baseUsername = baseUsername + "user";
        }

        String username = baseUsername;
        int counter = 1;
        while (userRepository.existsByUsername(username)) {
            username = baseUsername + counter;
            counter++;
        }
        return username;
    }
}

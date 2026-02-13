package com.docchat.demo.controller;

import com.docchat.demo.dto.RegisterDto;
import com.docchat.demo.entity.AccountRecoveryToken;
import com.docchat.demo.entity.EmailVerificationToken;
import com.docchat.demo.entity.User;
import com.docchat.demo.repository.AccountRecoveryTokenRepository;
import com.docchat.demo.repository.EmailVerificationTokenRepository;
import com.docchat.demo.repository.UserRepository;
import com.docchat.demo.service.EmailService;
import jakarta.transaction.Transactional;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.Optional;

@Slf4j
@Controller
@RequiredArgsConstructor
public class AuthController {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;
    private final EmailVerificationTokenRepository tokenRepository;
    private final AccountRecoveryTokenRepository recoveryTokenRepository;

    @GetMapping("/register")
    public String registerForm(Model model) {
        model.addAttribute("registerDto", new RegisterDto());
        return "register";
    }

    @PostMapping("/register")
    public String register(@Valid @ModelAttribute RegisterDto registerDto,
                           BindingResult bindingResult, Model model) {

        // 비밀번호 확인 일치 검증
        if (!registerDto.getPassword().equals(registerDto.getPasswordConfirm())) {
            bindingResult.rejectValue("passwordConfirm", "error.passwordConfirm",
                    "비밀번호가 일치하지 않습니다.");
        }

        // 아이디 중복 검증
        if (userRepository.existsByUsername(registerDto.getUsername())) {
            bindingResult.rejectValue("username", "error.username",
                    "이미 사용 중인 아이디입니다.");
        }

        // 이메일 중복 검증
        if (userRepository.existsByEmail(registerDto.getEmail())) {
            bindingResult.rejectValue("email", "error.email",
                    "이미 사용 중인 이메일입니다.");
        }

        if (bindingResult.hasErrors()) {
            return "register";
        }

        // 사용자 생성 및 저장 (emailVerified=false가 기본값)
        User user = User.builder()
                .username(registerDto.getUsername())
                .password(passwordEncoder.encode(registerDto.getPassword()))
                .email(registerDto.getEmail())
                .build();
        userRepository.save(user);

        // 인증 토큰 생성 + 인증 메일 발송
        String token = emailService.createVerificationToken(user);
        emailService.sendVerificationEmail(user, token);

        log.info("회원가입 완료, 인증 메일 발송: username={}, email={}", user.getUsername(), user.getEmail());
        return "redirect:/login?needVerification";
    }

    /**
     * 이메일 인증 링크 클릭 시 처리
     */
    @Transactional
    @GetMapping("/verify-email")
    public String verifyEmail(@RequestParam("token") String token, Model model) {
        Optional<EmailVerificationToken> optionalToken = tokenRepository.findByToken(token);

        if (optionalToken.isEmpty()) {
            model.addAttribute("status", "invalid");
            return "verify-result";
        }

        EmailVerificationToken verificationToken = optionalToken.get();

        if (verificationToken.isExpired()) {
            model.addAttribute("status", "expired");
            model.addAttribute("email", verificationToken.getUser().getEmail());
            return "verify-result";
        }

        // 이메일 인증 처리
        User user = verificationToken.getUser();
        user.verifyEmail();
        userRepository.save(user);

        // 사용된 토큰 삭제
        tokenRepository.deleteAllByUser(user);

        log.info("이메일 인증 완료: username={}", user.getUsername());
        model.addAttribute("status", "success");
        return "verify-result";
    }

    /**
     * 인증 메일 재발송
     */
    @PostMapping("/resend-verification")
    public String resendVerification(@RequestParam("email") String email, Model model) {
        Optional<User> optionalUser = userRepository.findByEmail(email);

        if (optionalUser.isEmpty()) {
            model.addAttribute("status", "invalid");
            return "verify-result";
        }

        User user = optionalUser.get();

        if (user.isEmailVerified()) {
            model.addAttribute("status", "already_verified");
            return "verify-result";
        }

        // 새 토큰 생성 + 메일 재발송
        String token = emailService.createVerificationToken(user);
        emailService.sendVerificationEmail(user, token);

        log.info("인증 메일 재발송: email={}", email);
        model.addAttribute("status", "resent");
        return "verify-result";
    }

    // ==================== 아이디 찾기 ====================

    @GetMapping("/find-username")
    public String findUsernameForm() {
        return "find-username";
    }

    @PostMapping("/find-username")
    public String findUsername(@RequestParam("email") String email, Model model) {
        Optional<User> optionalUser = userRepository.findByEmail(email);

        if (optionalUser.isPresent()) {
            User user = optionalUser.get();
            String token = emailService.createAccountRecoveryToken(user, AccountRecoveryToken.TokenType.FIND_USERNAME);
            emailService.sendFindUsernameEmail(user, token);
            log.info("아이디 찾기 인증 메일 발송: email={}", email);
        }

        // 보안: 이메일 존재 여부와 관계없이 동일한 응답
        model.addAttribute("status", "sent");
        model.addAttribute("email", email);
        return "find-username";
    }

    @Transactional
    @GetMapping("/find-username/verify")
    public String verifyFindUsername(@RequestParam("token") String tokenStr, Model model) {
        Optional<AccountRecoveryToken> optionalToken = recoveryTokenRepository.findByToken(tokenStr);

        if (optionalToken.isEmpty()) {
            model.addAttribute("status", "invalid");
            return "find-username";
        }

        AccountRecoveryToken recoveryToken = optionalToken.get();

        if (recoveryToken.getTokenType() != AccountRecoveryToken.TokenType.FIND_USERNAME) {
            model.addAttribute("status", "invalid");
            return "find-username";
        }

        if (recoveryToken.isExpired() || recoveryToken.isUsed()) {
            model.addAttribute("status", "expired");
            return "find-username";
        }

        // 토큰 사용 처리
        recoveryToken.markUsed();

        User user = recoveryToken.getUser();
        model.addAttribute("status", "found");
        model.addAttribute("foundUsername", user.getUsername());
        log.info("아이디 찾기 완료: username={}", user.getUsername());
        return "find-username";
    }

    // ==================== 비밀번호 재설정 ====================

    @GetMapping("/reset-password/request")
    public String resetPasswordRequestForm() {
        return "reset-password-request";
    }

    @PostMapping("/reset-password/request")
    public String requestPasswordReset(@RequestParam("username") String username,
                                       @RequestParam("email") String email,
                                       Model model) {
        Optional<User> optionalUser = userRepository.findByUsername(username);

        if (optionalUser.isPresent()) {
            User user = optionalUser.get();

            if (user.getEmail().equals(email)) {
                // OAuth2 사용자는 비밀번호 재설정 불가
                if (!"LOCAL".equals(user.getProvider())) {
                    model.addAttribute("status", "oauth_user");
                    return "reset-password-request";
                }

                String token = emailService.createAccountRecoveryToken(user, AccountRecoveryToken.TokenType.RESET_PASSWORD);
                emailService.sendPasswordResetEmail(user, token);
                log.info("비밀번호 재설정 메일 발송: username={}", username);
            }
        }

        // 보안: 아이디/이메일 존재 여부와 관계없이 동일한 응답
        model.addAttribute("status", "sent");
        return "reset-password-request";
    }

    @GetMapping("/reset-password")
    public String resetPasswordForm(@RequestParam("token") String tokenStr, Model model) {
        Optional<AccountRecoveryToken> optionalToken = recoveryTokenRepository.findByToken(tokenStr);

        if (optionalToken.isEmpty()
                || optionalToken.get().getTokenType() != AccountRecoveryToken.TokenType.RESET_PASSWORD
                || optionalToken.get().isExpired()
                || optionalToken.get().isUsed()) {
            model.addAttribute("status", "invalid");
            return "reset-password";
        }

        model.addAttribute("token", tokenStr);
        return "reset-password";
    }

    @Transactional
    @PostMapping("/reset-password")
    public String resetPassword(@RequestParam("token") String tokenStr,
                                @RequestParam("password") String password,
                                @RequestParam("passwordConfirm") String passwordConfirm,
                                Model model) {
        // 비밀번호 검증
        if (password.length() < 4) {
            model.addAttribute("token", tokenStr);
            model.addAttribute("error", "비밀번호는 4자 이상으로 입력해주세요.");
            return "reset-password";
        }

        if (!password.equals(passwordConfirm)) {
            model.addAttribute("token", tokenStr);
            model.addAttribute("error", "비밀번호가 일치하지 않습니다.");
            return "reset-password";
        }

        // 토큰 검증
        Optional<AccountRecoveryToken> optionalToken = recoveryTokenRepository.findByToken(tokenStr);

        if (optionalToken.isEmpty()
                || optionalToken.get().getTokenType() != AccountRecoveryToken.TokenType.RESET_PASSWORD
                || optionalToken.get().isExpired()
                || optionalToken.get().isUsed()) {
            model.addAttribute("status", "invalid");
            return "reset-password";
        }

        AccountRecoveryToken recoveryToken = optionalToken.get();
        recoveryToken.markUsed();

        User user = recoveryToken.getUser();
        user.updatePassword(passwordEncoder.encode(password));
        userRepository.save(user);

        log.info("비밀번호 재설정 완료: username={}", user.getUsername());
        model.addAttribute("status", "success");
        return "reset-password";
    }
}

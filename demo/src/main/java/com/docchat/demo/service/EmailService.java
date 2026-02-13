package com.docchat.demo.service;

import com.docchat.demo.entity.AccountRecoveryToken;
import com.docchat.demo.entity.EmailVerificationToken;
import com.docchat.demo.entity.User;
import com.docchat.demo.repository.AccountRecoveryTokenRepository;
import com.docchat.demo.repository.EmailVerificationTokenRepository;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class EmailService {

    private final JavaMailSender mailSender;
    private final EmailVerificationTokenRepository tokenRepository;
    private final AccountRecoveryTokenRepository recoveryTokenRepository;

    @Value("${app.base-url}")
    private String baseUrl;

    @Value("${app.email-verification.expiry-hours}")
    private int expiryHours;

    /**
     * 인증 토큰 생성: 기존 토큰 삭제 → UUID 토큰 생성 → 24시간 만료 설정 → 저장
     */
    @Transactional
    public String createVerificationToken(User user) {
        // 기존 토큰 삭제
        tokenRepository.deleteAllByUser(user);

        // 새 토큰 생성
        String token = UUID.randomUUID().toString();
        EmailVerificationToken verificationToken = EmailVerificationToken.builder()
                .token(token)
                .user(user)
                .expiresAt(LocalDateTime.now().plusHours(expiryHours))
                .build();
        tokenRepository.save(verificationToken);

        log.info("인증 토큰 생성 완료: userId={}, token={}", user.getId(), token);
        return token;
    }

    /**
     * 인증 메일 비동기 발송
     */
    @Async
    public void sendVerificationEmail(User user, String token) {
        String verifyUrl = baseUrl + "/verify-email?token=" + token;

        String htmlContent = """
                <!DOCTYPE html>
                <html>
                <head>
                    <meta charset="UTF-8">
                </head>
                <body style="margin: 0; padding: 0; background-color: #000; font-family: 'Segoe UI', Tahoma, Geneva, Verdana, sans-serif;">
                    <div style="max-width: 500px; margin: 40px auto; background-color: #1a1a1a; border-radius: 12px; padding: 40px; box-shadow: 0 4px 20px rgba(0,0,0,0.5);">
                        <h1 style="color: #fff; text-align: center; font-size: 28px; margin-bottom: 8px;">DocChat</h1>
                        <p style="color: #888; text-align: center; font-size: 14px; margin-bottom: 30px;">이메일 인증</p>

                        <p style="color: #ccc; font-size: 14px; line-height: 1.6; margin-bottom: 20px;">
                            안녕하세요, <strong style="color: #fff;">%s</strong>님!<br>
                            DocChat 회원가입을 완료하려면 아래 버튼을 클릭하여 이메일을 인증해주세요.
                        </p>

                        <div style="text-align: center; margin: 30px 0;">
                            <a href="%s"
                               style="display: inline-block; background-color: #4a90d9; color: #fff; text-decoration: none;
                                      padding: 14px 40px; border-radius: 6px; font-size: 15px; font-weight: 500;">
                                이메일 인증하기
                            </a>
                        </div>

                        <p style="color: #666; font-size: 12px; line-height: 1.5; margin-top: 30px;">
                            이 링크는 %d시간 동안 유효합니다.<br>
                            본인이 요청하지 않은 경우 이 이메일을 무시해주세요.
                        </p>

                        <hr style="border: none; border-top: 1px solid #333; margin: 20px 0;">
                        <p style="color: #555; font-size: 11px; text-align: center;">
                            버튼이 작동하지 않는 경우 아래 링크를 브라우저에 직접 입력해주세요:<br>
                            <a href="%s" style="color: #4a90d9; word-break: break-all;">%s</a>
                        </p>
                    </div>
                </body>
                </html>
                """.formatted(user.getUsername(), verifyUrl, expiryHours, verifyUrl, verifyUrl);

        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setTo(user.getEmail());
            helper.setSubject("[DocChat] 이메일 인증을 완료해주세요");
            helper.setText(htmlContent, true);

            mailSender.send(message);
            log.info("인증 메일 발송 완료: email={}", user.getEmail());
        } catch (MessagingException e) {
            log.error("인증 메일 발송 실패: email={}, error={}", user.getEmail(), e.getMessage());
        }
    }

    /**
     * 계정 복구 토큰 생성 (아이디 찾기 / 비밀번호 재설정 공용)
     */
    @Transactional
    public String createAccountRecoveryToken(User user, AccountRecoveryToken.TokenType tokenType) {
        // 동일 타입 기존 토큰 삭제
        recoveryTokenRepository.deleteAllByUserAndTokenType(user, tokenType);

        // 새 토큰 생성 (1시간 만료)
        String token = UUID.randomUUID().toString();
        AccountRecoveryToken recoveryToken = AccountRecoveryToken.builder()
                .token(token)
                .user(user)
                .tokenType(tokenType)
                .expiresAt(LocalDateTime.now().plusHours(1))
                .build();
        recoveryTokenRepository.save(recoveryToken);

        log.info("계정 복구 토큰 생성: userId={}, type={}", user.getId(), tokenType);
        return token;
    }

    /**
     * 아이디 찾기 인증 메일 발송
     */
    @Async
    public void sendFindUsernameEmail(User user, String token) {
        String verifyUrl = baseUrl + "/find-username/verify?token=" + token;

        String htmlContent = """
                <!DOCTYPE html>
                <html>
                <head>
                    <meta charset="UTF-8">
                </head>
                <body style="margin: 0; padding: 0; background-color: #000; font-family: 'Segoe UI', Tahoma, Geneva, Verdana, sans-serif;">
                    <div style="max-width: 500px; margin: 40px auto; background-color: #1a1a1a; border-radius: 12px; padding: 40px; box-shadow: 0 4px 20px rgba(0,0,0,0.5);">
                        <h1 style="color: #fff; text-align: center; font-size: 28px; margin-bottom: 8px;">DocChat</h1>
                        <p style="color: #888; text-align: center; font-size: 14px; margin-bottom: 30px;">아이디 찾기</p>

                        <p style="color: #ccc; font-size: 14px; line-height: 1.6; margin-bottom: 20px;">
                            아이디 찾기를 요청하셨습니다.<br>
                            아래 버튼을 클릭하면 아이디를 확인하실 수 있습니다.
                        </p>

                        <div style="text-align: center; margin: 30px 0;">
                            <a href="%s"
                               style="display: inline-block; background-color: #4a90d9; color: #fff; text-decoration: none;
                                      padding: 14px 40px; border-radius: 6px; font-size: 15px; font-weight: 500;">
                                아이디 확인하기
                            </a>
                        </div>

                        <p style="color: #666; font-size: 12px; line-height: 1.5; margin-top: 30px;">
                            이 링크는 1시간 동안 유효합니다.<br>
                            본인이 요청하지 않은 경우 이 이메일을 무시해주세요.
                        </p>

                        <hr style="border: none; border-top: 1px solid #333; margin: 20px 0;">
                        <p style="color: #555; font-size: 11px; text-align: center;">
                            버튼이 작동하지 않는 경우 아래 링크를 브라우저에 직접 입력해주세요:<br>
                            <a href="%s" style="color: #4a90d9; word-break: break-all;">%s</a>
                        </p>
                    </div>
                </body>
                </html>
                """.formatted(verifyUrl, verifyUrl, verifyUrl);

        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setTo(user.getEmail());
            helper.setSubject("[DocChat] 아이디 찾기 인증");
            helper.setText(htmlContent, true);

            mailSender.send(message);
            log.info("아이디 찾기 메일 발송 완료: email={}", user.getEmail());
        } catch (MessagingException e) {
            log.error("아이디 찾기 메일 발송 실패: email={}, error={}", user.getEmail(), e.getMessage());
        }
    }

    /**
     * 비밀번호 재설정 메일 발송
     */
    @Async
    public void sendPasswordResetEmail(User user, String token) {
        String resetUrl = baseUrl + "/reset-password?token=" + token;

        String htmlContent = """
                <!DOCTYPE html>
                <html>
                <head>
                    <meta charset="UTF-8">
                </head>
                <body style="margin: 0; padding: 0; background-color: #000; font-family: 'Segoe UI', Tahoma, Geneva, Verdana, sans-serif;">
                    <div style="max-width: 500px; margin: 40px auto; background-color: #1a1a1a; border-radius: 12px; padding: 40px; box-shadow: 0 4px 20px rgba(0,0,0,0.5);">
                        <h1 style="color: #fff; text-align: center; font-size: 28px; margin-bottom: 8px;">DocChat</h1>
                        <p style="color: #888; text-align: center; font-size: 14px; margin-bottom: 30px;">비밀번호 재설정</p>

                        <p style="color: #ccc; font-size: 14px; line-height: 1.6; margin-bottom: 20px;">
                            안녕하세요, <strong style="color: #fff;">%s</strong>님!<br>
                            비밀번호 재설정을 요청하셨습니다.<br>
                            아래 버튼을 클릭하여 새 비밀번호를 설정해주세요.
                        </p>

                        <div style="text-align: center; margin: 30px 0;">
                            <a href="%s"
                               style="display: inline-block; background-color: #4a90d9; color: #fff; text-decoration: none;
                                      padding: 14px 40px; border-radius: 6px; font-size: 15px; font-weight: 500;">
                                비밀번호 재설정하기
                            </a>
                        </div>

                        <p style="color: #666; font-size: 12px; line-height: 1.5; margin-top: 30px;">
                            이 링크는 1시간 동안 유효합니다.<br>
                            본인이 요청하지 않은 경우 이 이메일을 무시해주세요.
                        </p>

                        <hr style="border: none; border-top: 1px solid #333; margin: 20px 0;">
                        <p style="color: #555; font-size: 11px; text-align: center;">
                            버튼이 작동하지 않는 경우 아래 링크를 브라우저에 직접 입력해주세요:<br>
                            <a href="%s" style="color: #4a90d9; word-break: break-all;">%s</a>
                        </p>
                    </div>
                </body>
                </html>
                """.formatted(user.getUsername(), resetUrl, resetUrl, resetUrl);

        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setTo(user.getEmail());
            helper.setSubject("[DocChat] 비밀번호 재설정");
            helper.setText(htmlContent, true);

            mailSender.send(message);
            log.info("비밀번호 재설정 메일 발송 완료: email={}", user.getEmail());
        } catch (MessagingException e) {
            log.error("비밀번호 재설정 메일 발송 실패: email={}, error={}", user.getEmail(), e.getMessage());
        }
    }
}

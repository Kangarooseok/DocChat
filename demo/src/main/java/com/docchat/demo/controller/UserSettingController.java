package com.docchat.demo.controller;

import com.docchat.demo.dto.UserSettingDto;
import com.docchat.demo.service.UserSettingService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;

@RestController
@RequestMapping("/api/user/settings")
@RequiredArgsConstructor
public class UserSettingController {

    private final UserSettingService userSettingService;

    @GetMapping("/upload")
    public ResponseEntity<UserSettingDto.UploadSettings> getUploadSettings(
            Principal principal) {
        UserSettingDto.UploadSettings settings =
                userSettingService.getUploadSettings(principal.getName());
        return ResponseEntity.ok(settings);
    }

    @PostMapping("/upload")
    public ResponseEntity<Void> saveUploadSettings(
            Principal principal,
            @RequestBody UserSettingDto.UploadSettings settings) {
        userSettingService.saveUploadSettings(principal.getName(), settings);
        return ResponseEntity.ok().build();
    }
}

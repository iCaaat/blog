package com.quzhijie.server.features.steam.controller;

import com.quzhijie.server.features.steam.dto.SteamDtos;
import com.quzhijie.server.features.steam.service.SteamSettingsService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/admin/steam")
public class AdminSteamController {
    private final SteamSettingsService settings;

    @GetMapping("/config")
    public SteamDtos.AdminSettingsView getConfig() {
        return settings.view();
    }

    @PutMapping("/config")
    public SteamDtos.AdminSettingsView saveConfig(@Valid @RequestBody SteamDtos.AdminSettingsDraft draft) {
        return settings.save(draft);
    }

    @PostMapping("/test")
    public SteamDtos.ConnectivityTestResult test() {
        return settings.testConnectivity();
    }
}

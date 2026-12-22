package com.quzhijie.server.features.diary.controller;

import com.quzhijie.server.features.passcodes.PasscodeScope;
import com.quzhijie.server.features.passcodes.dto.AccessPasscode;
import com.quzhijie.server.features.passcodes.service.AccessPasscodeService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
public class DiaryAccessController {
    private final AccessPasscodeService passcodes;

    @GetMapping("/api/admin/diary-passcodes")
    public List<AccessPasscode.Summary> list() {
        return passcodes.list(PasscodeScope.DIARY);
    }

    @PostMapping("/api/admin/diary-passcodes")
    public ResponseEntity<Void> create(@Valid @RequestBody AccessPasscode.Create draft) {
        passcodes.create(PasscodeScope.DIARY, draft);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/api/admin/diary-passcodes/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        passcodes.delete(PasscodeScope.DIARY, id.toString());
        return ResponseEntity.noContent().build();
    }
}

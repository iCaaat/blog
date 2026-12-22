package com.quzhijie.server.features.passcodes.controller;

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
@RequestMapping("/api/admin/passcodes/{scope}")
public class AdminPasscodeController {
    private final AccessPasscodeService passcodes;

    @GetMapping
    public List<AccessPasscode.Summary> list(@PathVariable String scope) {
        return passcodes.list(PasscodeScope.fromPath(scope));
    }

    @PostMapping
    public ResponseEntity<Void> create(@PathVariable String scope, @Valid @RequestBody AccessPasscode.Create draft) {
        passcodes.create(PasscodeScope.fromPath(scope), draft);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/{id}/validity")
    public ResponseEntity<Void> updateValidity(@PathVariable String scope, @PathVariable UUID id,
                                               @Valid @RequestBody AccessPasscode.Validity draft) {
        passcodes.updateValidity(PasscodeScope.fromPath(scope), id.toString(), draft.validityHours());
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable String scope, @PathVariable UUID id) {
        passcodes.delete(PasscodeScope.fromPath(scope), id.toString());
        return ResponseEntity.noContent().build();
    }
}

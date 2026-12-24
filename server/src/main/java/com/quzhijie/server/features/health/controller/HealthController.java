package com.quzhijie.server.features.health.controller;

import com.quzhijie.server.features.health.dto.MedicationRecord;
import com.quzhijie.server.features.health.dto.MedicationDraft;
import com.quzhijie.server.features.health.dto.HealthStatus;
import com.quzhijie.server.features.health.dto.MedicineCatalog;
import com.quzhijie.server.features.health.service.HealthService;
import com.quzhijie.server.features.health.service.HealthStatusService;
import com.quzhijie.server.features.health.service.MedicineCatalogService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/health")
public class HealthController {
    private final HealthService health;
    private final HealthStatusService status;
    private final MedicineCatalogService catalog;

    // This path requires the HEALTH passcode in SecurityConfig and the MVC passcode interceptor.
    @GetMapping("/medicines")
    public List<MedicineCatalog.Choice> medicines() {
        return catalog.activeChoices();
    }

    @GetMapping("/status")
    public HealthStatus.Snapshot status() {
        return status.snapshot();
    }

    @PutMapping("/abnormalities/{id}")
    public HealthStatus.Abnormality saveAbnormality(@PathVariable UUID id,
                                                    @Valid @RequestBody HealthStatus.AbnormalityDraft draft,
                                                    HttpServletRequest request) {
        requireWriteIntent(request);
        return status.saveAbnormality(id.toString(), draft);
    }

    @DeleteMapping("/abnormalities/{id}")
    public ResponseEntity<Void> deleteAbnormality(@PathVariable UUID id, @RequestParam @Min(1) int revision,
                                                 HttpServletRequest request) {
        requireWriteIntent(request);
        status.deleteAbnormality(id.toString(), revision);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/measurements/{id}")
    public HealthStatus.Measurement saveMeasurement(@PathVariable UUID id,
                                                    @Valid @RequestBody HealthStatus.MeasurementDraft draft,
                                                    HttpServletRequest request) {
        requireWriteIntent(request);
        return status.saveMeasurement(id.toString(), draft);
    }

    @DeleteMapping("/measurements/{id}")
    public ResponseEntity<Void> deleteMeasurement(@PathVariable UUID id, @RequestParam @Min(1) int revision,
                                                 HttpServletRequest request) {
        requireWriteIntent(request);
        status.deleteMeasurement(id.toString(), revision);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/medications")
    public List<MedicationRecord> medications() {
        return health.medications();
    }

    @PutMapping("/medications/{id}")
    public MedicationRecord save(@PathVariable UUID id, @Valid @RequestBody MedicationDraft draft,
                                 HttpServletRequest request) {
        requireWriteIntent(request);
        return health.save(id.toString(), draft);
    }

    @DeleteMapping("/medications/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id, @RequestParam @Min(1) int revision,
                                       HttpServletRequest request) {
        requireWriteIntent(request);
        health.delete(id.toString(), revision);
        return ResponseEntity.noContent().build();
    }

    private void requireWriteIntent(HttpServletRequest request) {
        if (!"1".equals(request.getHeader("X-Blog-Health"))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "请求校验失败");
        }
    }
}

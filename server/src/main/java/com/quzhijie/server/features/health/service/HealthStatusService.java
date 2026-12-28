package com.quzhijie.server.features.health.service;

import com.quzhijie.server.features.health.dto.HealthStatus;
import com.quzhijie.server.features.health.mapper.HealthStatusMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

@Service
@RequiredArgsConstructor
public class HealthStatusService {
    private final HealthStatusMapper records;

    public HealthStatus.Snapshot snapshot() {
        return new HealthStatus.Snapshot(records.abnormalities(), records.measurements());
    }

    public HealthStatus.Abnormality saveAbnormality(String id, HealthStatus.AbnormalityDraft draft) {
        var observed = minute(draft.observedAt());
        var resolved = draft.resolvedAt() == null ? null : minute(draft.resolvedAt());
        if (resolved != null && resolved.isBefore(observed)) {
            throw invalid("恢复时间不能早于发现时间");
        }
        String description = draft.description() == null || draft.description().isBlank()
                ? null : draft.description().strip();
        String duration = draft.duration() == null || draft.duration().isBlank()
                ? null : draft.duration().strip();
        var entry = new HealthStatus.Abnormality(id, draft.region(), draft.title().strip(), description,
                duration, observed, resolved, draft.revision() + 1);
        if (draft.revision() == 0) {
            try {
                records.insertAbnormality(entry);
                return entry;
            } catch (DuplicateKeyException duplicate) {
                return verifyRetry(entry, records.abnormality(id));
            }
        }
        if (records.updateAbnormality(entry, draft.revision()) == 1) return entry;
        return verifyRetry(entry, records.abnormality(id));
    }

    public HealthStatus.Measurement saveMeasurement(String id, HealthStatus.MeasurementDraft draft) {
        if ((draft.systolic() == null) != (draft.diastolic() == null)) {
            throw invalid("血压需要同时填写收缩压和舒张压");
        }
        if (draft.heightCm() == null && draft.weightKg() == null && draft.systolic() == null) {
            throw invalid("请至少填写一项测量结果");
        }
        var entry = new HealthStatus.Measurement(id, minute(draft.measuredAt()),
                scale(draft.heightCm()), scale(draft.weightKg()), draft.systolic(), draft.diastolic(),
                draft.revision() + 1);
        if (draft.revision() == 0) {
            try {
                records.insertMeasurement(entry);
                return entry;
            } catch (DuplicateKeyException duplicate) {
                return verifyRetry(entry, records.measurement(id));
            }
        }
        if (records.updateMeasurement(entry, draft.revision()) == 1) return entry;
        return verifyRetry(entry, records.measurement(id));
    }

    public void deleteAbnormality(String id, int revision) {
        if (records.deleteAbnormality(id, revision) == 0 && records.abnormality(id) != null) throw conflict();
    }

    public void deleteMeasurement(String id, int revision) {
        if (records.deleteMeasurement(id, revision) == 0 && records.measurement(id) != null) throw conflict();
    }

    private static LocalDateTime minute(LocalDateTime time) {
        if (time.getYear() < 1000 || time.getYear() > 9999) throw invalid("记录时间无效");
        return time.truncatedTo(ChronoUnit.MINUTES);
    }

    private static BigDecimal scale(BigDecimal value) {
        return value == null ? null : value.setScale(2);
    }

    private static <T> T verifyRetry(T expected, T actual) {
        if (expected.equals(actual)) return actual;
        if (actual == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "该记录已不存在");
        throw conflict();
    }

    private static ResponseStatusException invalid(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }

    private static ResponseStatusException conflict() {
        return new ResponseStatusException(HttpStatus.CONFLICT, "该记录已更新，请刷新后重试");
    }
}

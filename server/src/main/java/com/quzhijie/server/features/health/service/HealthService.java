package com.quzhijie.server.features.health.service;

import com.quzhijie.server.features.health.dto.MedicationRecord;
import com.quzhijie.server.features.health.dto.MedicationDraft;
import com.quzhijie.server.features.health.mapper.MedicationMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.temporal.ChronoUnit;
import java.util.List;

@Service
@RequiredArgsConstructor
public class HealthService {
    private final MedicationMapper medications;

    public List<MedicationRecord> medications() {
        return medications.list();
    }

    public MedicationRecord save(String id, MedicationDraft draft) {
        int year = draft.medicationDate().getYear();
        if (year < 1000 || year > 9999) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "服药日期无效");
        }
        var record = new MedicationRecord(id, draft.medicationDate(),
                draft.medicationTime().truncatedTo(ChronoUnit.MINUTES), draft.medicationName().strip(),
                optionalText(draft.dosage()), optionalText(draft.frequency()), optionalText(draft.notes()),
                draft.revision() + 1);
        if (draft.revision() == 0) {
            try {
                medications.insert(record);
                return record;
            } catch (DuplicateKeyException duplicate) {
                return verifyRetry(record);
            }
        }
        if (medications.update(record, draft.revision()) == 1) return record;
        return verifyRetry(record);
    }

    public void delete(String id, int revision) {
        if (medications.delete(id, revision) == 0 && medications.find(id) != null) {
            throw conflict();
        }
    }

    private MedicationRecord verifyRetry(MedicationRecord expected) {
        var actual = medications.find(expected.id());
        if (expected.equals(actual)) return actual;
        if (actual == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "该服药记录已不存在");
        }
        throw conflict();
    }

    private ResponseStatusException conflict() {
        return new ResponseStatusException(HttpStatus.CONFLICT, "该服药记录已更新，请刷新后重试");
    }

    private String optionalText(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}

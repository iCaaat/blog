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
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class HealthService {
    private final MedicationMapper medications;
    private final MedicineCatalogService catalog;

    public List<MedicationRecord> medications() {
        return medications.list();
    }

    public MedicationRecord save(String id, MedicationDraft draft) {
        int year = draft.medicationDate().getYear();
        if (year < 1000 || year > 9999) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "服药日期无效");
        }
        var existing = medications.find(id);
        String medicineId = draft.medicineId() == null ? null : draft.medicineId().toString();
        String name;
        if (existing != null && Objects.equals(existing.medicineId(), medicineId)) {
            // A saved record keeps its original name even when the catalog is renamed.
            if (medicineId == null && draft.revision() == 0) throw chooseMedicine();
            name = existing.medicationName();
        } else {
            if (medicineId == null) throw chooseMedicine();
            name = catalog.requireActive(medicineId).name();
        }
        var record = new MedicationRecord(id, draft.medicationDate(),
                draft.medicationTime().truncatedTo(ChronoUnit.MINUTES), name, medicineId,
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

    private ResponseStatusException chooseMedicine() {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, "请从药品目录选择药品");
    }

    private String optionalText(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}

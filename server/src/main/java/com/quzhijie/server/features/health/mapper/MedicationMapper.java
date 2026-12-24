package com.quzhijie.server.features.health.mapper;

import com.quzhijie.server.features.health.dto.MedicationRecord;
import org.apache.ibatis.annotations.*;

import java.util.List;

@Mapper
public interface MedicationMapper {
    @Select("""
            SELECT id, medication_date, medication_time, medication_name, medicine_id, dosage, frequency, notes, revision
            FROM health_medications ORDER BY medication_date DESC, medication_time DESC, created_at DESC, id
            """)
    List<MedicationRecord> list();

    @Select("""
            SELECT id, medication_date, medication_time, medication_name, medicine_id, dosage, frequency, notes, revision
            FROM health_medications WHERE id = #{id}
            """)
    MedicationRecord find(String id);

    @Insert("""
            INSERT INTO health_medications
                (id, medication_date, medication_time, medication_name, medicine_id, dosage, frequency, notes, revision)
            VALUES (#{id}, #{medicationDate}, #{medicationTime}, #{medicationName}, #{medicineId},
                    #{dosage}, #{frequency}, #{notes}, #{revision})
            """)
    void insert(MedicationRecord record);

    @Update("""
            UPDATE health_medications SET medication_date = #{record.medicationDate},
                medication_time = #{record.medicationTime}, medication_name = #{record.medicationName},
                medicine_id = #{record.medicineId},
                dosage = #{record.dosage}, frequency = #{record.frequency}, notes = #{record.notes},
                revision = #{record.revision}
            WHERE id = #{record.id} AND revision = #{expectedRevision}
            """)
    int update(MedicationRecord record, int expectedRevision);

    @Delete("DELETE FROM health_medications WHERE id = #{id} AND revision = #{revision}")
    int delete(String id, int revision);
}

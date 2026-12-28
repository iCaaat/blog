package com.quzhijie.server.features.health.mapper;

import com.quzhijie.server.features.health.dto.HealthStatus;
import org.apache.ibatis.annotations.*;

import java.util.List;

@Mapper
public interface HealthStatusMapper {
    String ABNORMALITY_COLUMNS = "id, region, title, description, duration, observed_at, resolved_at, revision";
    String MEASUREMENT_COLUMNS = "id, measured_at, height_cm, weight_kg, systolic, diastolic, revision";

    @Select("SELECT " + ABNORMALITY_COLUMNS + " FROM health_abnormalities ORDER BY observed_at DESC, created_at DESC, id")
    List<HealthStatus.Abnormality> abnormalities();

    @Select("SELECT " + ABNORMALITY_COLUMNS + " FROM health_abnormalities WHERE id = #{id}")
    HealthStatus.Abnormality abnormality(String id);

    @Insert("""
            INSERT INTO health_abnormalities (id, region, title, description, duration, observed_at, resolved_at, revision)
            VALUES (#{id}, #{region}, #{title}, #{description}, #{duration}, #{observedAt}, #{resolvedAt}, #{revision})
            """)
    void insertAbnormality(HealthStatus.Abnormality record);

    @Update("""
            UPDATE health_abnormalities SET region = #{entry.region}, title = #{entry.title},
                description = #{entry.description}, duration = #{entry.duration}, observed_at = #{entry.observedAt},
                resolved_at = #{entry.resolvedAt}, revision = #{entry.revision}
            WHERE id = #{entry.id} AND revision = #{revision}
            """)
    int updateAbnormality(HealthStatus.Abnormality entry, int revision);

    @Delete("DELETE FROM health_abnormalities WHERE id = #{id} AND revision = #{revision}")
    int deleteAbnormality(String id, int revision);

    @Select("SELECT " + MEASUREMENT_COLUMNS + " FROM health_measurements ORDER BY measured_at DESC, created_at DESC, id")
    List<HealthStatus.Measurement> measurements();

    @Select("SELECT " + MEASUREMENT_COLUMNS + " FROM health_measurements WHERE id = #{id}")
    HealthStatus.Measurement measurement(String id);

    @Insert("""
            INSERT INTO health_measurements (id, measured_at, height_cm, weight_kg, systolic, diastolic, revision)
            VALUES (#{id}, #{measuredAt}, #{heightCm}, #{weightKg}, #{systolic}, #{diastolic}, #{revision})
            """)
    void insertMeasurement(HealthStatus.Measurement record);

    @Update("""
            UPDATE health_measurements SET measured_at = #{entry.measuredAt}, height_cm = #{entry.heightCm},
                weight_kg = #{entry.weightKg}, systolic = #{entry.systolic}, diastolic = #{entry.diastolic},
                revision = #{entry.revision}
            WHERE id = #{entry.id} AND revision = #{revision}
            """)
    int updateMeasurement(HealthStatus.Measurement entry, int revision);

    @Delete("DELETE FROM health_measurements WHERE id = #{id} AND revision = #{revision}")
    int deleteMeasurement(String id, int revision);
}

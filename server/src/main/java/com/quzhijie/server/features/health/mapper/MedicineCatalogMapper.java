package com.quzhijie.server.features.health.mapper;

import com.quzhijie.server.features.health.dto.MedicineCatalog;
import org.apache.ibatis.annotations.*;

import java.util.List;

@Mapper
public interface MedicineCatalogMapper {
    String COLUMNS = "id, name, specification, manufacturer, default_dosage, default_frequency, notes, active, "
            + "image_file_id, leaflet_file_id, revision";

    @Select("SELECT " + COLUMNS + " FROM health_medicines WHERE (#{activeOnly} = FALSE OR active = TRUE)"
            + " ORDER BY active DESC, name, id")
    List<MedicineCatalog.Entry> list(boolean activeOnly);

    @Select("SELECT " + COLUMNS + " FROM health_medicines WHERE id = #{id}")
    MedicineCatalog.Entry find(String id);

    @Insert("""
            INSERT INTO health_medicines (id, name, specification, manufacturer, default_dosage,
                default_frequency, notes, active, revision)
            VALUES (#{id}, #{name}, #{specification}, #{manufacturer}, #{defaultDosage},
                #{defaultFrequency}, #{notes}, #{active}, #{revision})
            """)
    void insert(MedicineCatalog.Entry entry);

    @Update("""
            UPDATE health_medicines SET name = #{entry.name}, specification = #{entry.specification},
                manufacturer = #{entry.manufacturer}, default_dosage = #{entry.defaultDosage},
                default_frequency = #{entry.defaultFrequency}, notes = #{entry.notes}, active = #{entry.active},
                revision = #{entry.revision}
            WHERE id = #{entry.id} AND revision = #{expectedRevision}
            """)
    int update(MedicineCatalog.Entry entry, int expectedRevision);

    @Update("""
            UPDATE health_medicines SET image_file_id = #{fileId}, revision = revision + 1
            WHERE id = #{id} AND revision = #{revision}
            """)
    int setImage(String id, String fileId, int revision);

    @Update("""
            UPDATE health_medicines SET leaflet_file_id = #{fileId}, revision = revision + 1
            WHERE id = #{id} AND revision = #{revision}
            """)
    int setLeaflet(String id, String fileId, int revision);

    @Select("SELECT COUNT(*) FROM health_medicines WHERE image_file_id = #{fileId} OR leaflet_file_id = #{fileId}")
    int references(String fileId);
}

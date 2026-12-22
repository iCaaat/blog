package com.quzhijie.server.features.health.dto;

import java.time.LocalDate;
import java.time.LocalTime;

public record MedicationRecord(String id, LocalDate medicationDate, LocalTime medicationTime,
                               String medicationName, String dosage, String frequency, String notes, int revision) {}

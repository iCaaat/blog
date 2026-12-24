package com.quzhijie.server.features.files.enums;

public enum FilePurpose {
    GENERAL, ARTICLE_IMAGE, DIARY_IMAGE, ARTICLE_ATTACHMENT, SOFTWARE, DOCUMENT,
    HEALTH_MEDICINE_IMAGE, HEALTH_MEDICINE_LEAFLET;

    public static boolean isMedicineAttachment(String purpose) {
        return HEALTH_MEDICINE_IMAGE.name().equals(purpose) || HEALTH_MEDICINE_LEAFLET.name().equals(purpose);
    }
}

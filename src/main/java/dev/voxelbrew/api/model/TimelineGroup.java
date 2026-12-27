package dev.voxelbrew.api.model;

import lombok.NonNull;

/** Named range of consecutive modeling features, identified by its inclusive endpoints. */
public record TimelineGroup(
        String id,
        @NonNull String name,
        @NonNull Color color,
        String firstFeatureId,
        String lastFeatureId,
        boolean rolled) {
    /** Stable keys published in the project format. */
    public enum Color {
        GRAY,
        BLUE,
        TEAL,
        GREEN,
        ORANGE,
        RED,
        PURPLE
    }

    public TimelineGroup {
        CadDocument.identifier(id, "Timeline group ID");
        CadDocument.identifier(firstFeatureId, "First feature ID");
        CadDocument.identifier(lastFeatureId, "Last feature ID");
        name = name.strip();
        if (name.isBlank() || name.length() > 128 || name.codePoints().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException("Group name must contain 1–128 characters and no control characters");
        }
    }

    public TimelineGroup withRange(String first, String last) {
        return new TimelineGroup(id, name, color, first, last, rolled);
    }

    public TimelineGroup withRolled(boolean next) {
        return new TimelineGroup(id, name, color, firstFeatureId, lastFeatureId, next);
    }
}

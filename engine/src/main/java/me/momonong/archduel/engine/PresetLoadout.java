package me.momonong.archduel.engine;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

/** A chapter-owned preset with a stable ID and ordered, immutable component choices. */
public record PresetLoadout<T>(String id, String label, Set<T> features) {
    public PresetLoadout {
        features = Collections.unmodifiableSet(new LinkedHashSet<>(features));
    }
}

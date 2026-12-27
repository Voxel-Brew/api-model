package dev.voxelbrew.api.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.util.List;
import org.junit.jupiter.api.Test;

class TimelineGroupTest {
    private static Feature sketch(String id) {
        return new Feature.Sketch(id, id, new Feature.Plane("xy", 0), new Feature.Rectangle(0, 0, 10, 10));
    }

    private static TimelineGroup group(String id, String first, String last) {
        return new TimelineGroup(id, " Housing ", TimelineGroup.Color.BLUE, first, last, false);
    }

    @Test
    void acceptsAdjacentAndSingleFeatureGroups() {
        var document = new CadDocument("doc", List.of(sketch("a"), sketch("b"), sketch("c")), 3);
        var single = group("single", "a", "a");
        var pair = group("pair", "b", "c");
        assertThat(document.timelineGroups()).isEmpty();
        assertThat(document.withTimelineGroups(List.of(single, pair))
                        .withGcode(java.util.Map.of())
                        .timelineGroups())
                .containsExactly(single, pair);
        assertThat(single.name()).isEqualTo("Housing");
    }

    @Test
    void rejectsUnknownReversedOverlappingAndDuplicateRanges() {
        var document = new CadDocument("doc", List.of(sketch("a"), sketch("b"), sketch("c")), 0);
        assertThatIllegalArgumentException()
                .isThrownBy(() -> document.withTimelineGroups(List.of(group("one", "a", "missing"))));
        assertThatIllegalArgumentException()
                .isThrownBy(() -> document.withTimelineGroups(List.of(group("one", "b", "a"))));
        assertThatIllegalArgumentException()
                .isThrownBy(() -> document.withTimelineGroups(List.of(group("one", "a", "b"), group("two", "b", "c"))))
                .withMessageContaining("overlap");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> document.withTimelineGroups(List.of(group("one", "a", "a"), group("one", "b", "c"))))
                .withMessageContaining("Duplicate");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new TimelineGroup("one", " ", TimelineGroup.Color.BLUE, "a", "a", false));
        assertThatIllegalArgumentException().isThrownBy(() -> TimelineGroup.Color.valueOf("MAUVE"));
    }
}

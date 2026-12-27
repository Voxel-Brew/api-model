package dev.voxelbrew.api.model;

import java.util.BitSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import lombok.NonNull;

/** Immutable millimeter document. The cursor counts evaluated features. */
public record CadDocument(
        String id,
        List<Feature> features,
        int cursor,
        @NonNull dev.voxelbrew.api.model.printing.PrintSetup printSetup,
        @NonNull dev.voxelbrew.api.model.parameters.ParameterSet parameters,
        Map<String, BodyStyle> bodyStyles,
        Map<String, String> bodyNames,
        Map<String, String> featureNames,
        Map<String, List<String>> gcode,
        Map<String, dev.voxelbrew.api.model.printing.PrintArtifact> printArtifacts,
        List<TimelineGroup> timelineGroups) {
    public static CadDocument empty() {
        var ids = new dev.voxelbrew.api.model.UuidGenerator();
        return new CadDocument(
                Long.toString(ids.next()),
                List.of(),
                0,
                dev.voxelbrew.api.model.printing.PrintSetup.empty(),
                dev.voxelbrew.api.model.parameters.ParameterSet.empty().withUuidGenerator(ids));
    }

    public static void requireBodyName(String name) {
        if (name == null
                || name.isBlank()
                || name.length() > 128
                || name.codePoints().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException("Body name must contain 1–128 characters and no control characters");
        }
    }

    public static void identifier(String id, String field) {
        if (id == null || !id.matches("[A-Za-z0-9][A-Za-z0-9_.-]{0,127}")) {
            throw new IllegalArgumentException(
                    field + " must contain 1–128 letters, digits, dots, underscores or hyphens");
        }
    }

    private static void validateTimelineGroups(List<Feature> features, List<TimelineGroup> groups) {
        if (groups.isEmpty()) return;
        var positions = new HashMap<String, Integer>();
        for (int i = 0; i < features.size(); i++) {
            positions.put(features.get(i).id(), i);
        }
        var ids = new HashSet<String>();
        var grouped = new BitSet(features.size());
        for (var group : groups) {
            if (!ids.add(group.id())) {
                throw new IllegalArgumentException("Duplicate timeline group ID: " + group.id());
            }
            Integer first = positions.get(group.firstFeatureId());
            Integer last = positions.get(group.lastFeatureId());
            if (first == null || last == null || first > last) {
                throw new IllegalArgumentException("Invalid timeline group range: " + group.name());
            }
            int occupied = grouped.nextSetBit(first);
            if (occupied >= 0 && occupied <= last) {
                throw new IllegalArgumentException("Timeline groups cannot overlap: " + group.name());
            }
            grouped.set(first, last + 1);
        }
    }

    private static BodyStyle bodyStyle(
            String bodyId, List<Feature> features, Map<String, BodyStyle> bodyStyles, java.util.Set<String> visited) {
        var assigned = bodyStyles.get(bodyId);
        if (assigned != null) return assigned;
        if (!visited.add(bodyId)) return BodyStyle.DEFAULT;
        for (var feature : features) {
            if (feature instanceof Feature.SplitBody split
                    && (bodyId.equals(split.id() + ".negative") || bodyId.equals(split.id() + ".positive"))) {
                return outputStyle(split.body(), features, bodyStyles, visited);
            }
        }
        return BodyStyle.DEFAULT;
    }

    private static BodyStyle outputStyle(
            Feature.BodyRef output,
            List<Feature> features,
            Map<String, BodyStyle> bodyStyles,
            java.util.Set<String> visited) {
        for (var feature : features) {
            if (feature.id().equals(output.featureId())) {
                if (!visited.add("output:" + output.featureId())) return BodyStyle.DEFAULT;
                if (feature instanceof Feature.ThroughCut cut) {
                    return outputStyle(cut.body(), features, bodyStyles, visited);
                }
                if (feature instanceof Feature.EdgeFinish finish) {
                    return outputStyle(finish.body(), features, bodyStyles, visited);
                }
                if (feature instanceof Feature.Shell shell) {
                    return outputStyle(shell.body(), features, bodyStyles, visited);
                }
            }
        }
        return bodyStyle(output.featureId() + "." + output.outputName(), features, bodyStyles, visited);
    }

    public CadDocument(
            String id,
            List<Feature> features,
            int cursor,
            dev.voxelbrew.api.model.printing.PrintSetup printSetup,
            dev.voxelbrew.api.model.parameters.ParameterSet parameters,
            Map<String, BodyStyle> bodyStyles,
            Map<String, String> bodyNames,
            Map<String, String> featureNames,
            Map<String, List<String>> gcode) {
        this(id, features, cursor, printSetup, parameters, bodyStyles, bodyNames, featureNames, gcode, Map.of());
    }

    public CadDocument(
            String id,
            List<Feature> features,
            int cursor,
            dev.voxelbrew.api.model.printing.PrintSetup printSetup,
            dev.voxelbrew.api.model.parameters.ParameterSet parameters,
            Map<String, BodyStyle> bodyStyles,
            Map<String, String> bodyNames,
            Map<String, String> featureNames) {
        this(id, features, cursor, printSetup, parameters, bodyStyles, bodyNames, featureNames, Map.of());
    }

    public CadDocument(
            String id,
            List<Feature> features,
            int cursor,
            dev.voxelbrew.api.model.printing.PrintSetup printSetup,
            dev.voxelbrew.api.model.parameters.ParameterSet parameters,
            Map<String, BodyStyle> bodyStyles,
            Map<String, String> bodyNames) {
        this(id, features, cursor, printSetup, parameters, bodyStyles, bodyNames, Map.of());
    }

    public CadDocument(
            String id,
            List<Feature> features,
            int cursor,
            dev.voxelbrew.api.model.printing.PrintSetup printSetup,
            dev.voxelbrew.api.model.parameters.ParameterSet parameters,
            Map<String, BodyStyle> bodyStyles) {
        this(id, features, cursor, printSetup, parameters, bodyStyles, Map.of());
    }

    public CadDocument(
            String id,
            List<Feature> features,
            int cursor,
            dev.voxelbrew.api.model.printing.PrintSetup printSetup,
            dev.voxelbrew.api.model.parameters.ParameterSet parameters) {
        this(id, features, cursor, printSetup, parameters, Map.of());
    }

    public CadDocument(
            String id, List<Feature> features, int cursor, dev.voxelbrew.api.model.printing.PrintSetup printSetup) {
        this(id, features, cursor, printSetup, dev.voxelbrew.api.model.parameters.ParameterSet.empty());
    }

    public CadDocument(String id, List<Feature> features, int cursor) {
        this(id, features, cursor, dev.voxelbrew.api.model.printing.PrintSetup.empty());
    }

    public CadDocument(
            String id,
            List<Feature> features,
            int cursor,
            dev.voxelbrew.api.model.printing.PrintSetup printSetup,
            dev.voxelbrew.api.model.parameters.ParameterSet parameters,
            Map<String, BodyStyle> bodyStyles,
            Map<String, String> bodyNames,
            Map<String, String> featureNames,
            Map<String, List<String>> gcode,
            Map<String, dev.voxelbrew.api.model.printing.PrintArtifact> printArtifacts) {
        this(
                id,
                features,
                cursor,
                printSetup,
                parameters,
                bodyStyles,
                bodyNames,
                featureNames,
                gcode,
                printArtifacts,
                List.of());
    }

    public CadDocument {
        printArtifacts = Map.copyOf(printArtifacts);
        printArtifacts.keySet().forEach(plate -> identifier(plate, "Print artifact plate ID"));
        var jobs = new java.util.TreeMap<String, List<String>>();
        gcode.forEach((plate, lines) -> {
            identifier(plate, "G-code plate ID");
            var copy = List.copyOf(lines);
            if (copy.stream().anyMatch(line -> line.indexOf('\n') >= 0 || line.indexOf('\r') >= 0)) {
                throw new IllegalArgumentException("Each G-code element must contain one line");
            }
            if (!copy.isEmpty()) jobs.put(plate, copy);
        });
        gcode = Map.copyOf(jobs);

        bodyStyles = Map.copyOf(bodyStyles);
        bodyStyles.keySet().forEach(BodyStyle::requireBodyId);
        bodyNames = Map.copyOf(bodyNames);
        bodyNames.keySet().forEach(BodyStyle::requireBodyId);
        bodyNames.values().forEach(CadDocument::requireBodyName);
        featureNames = Map.copyOf(featureNames);
        featureNames.keySet().forEach(key -> identifier(key, "feature ID"));
        featureNames.values().forEach(CadDocument::requireBodyName);
        identifier(id, "document ID");
        features = List.copyOf(features);
        var ids = new HashSet<String>();
        for (Feature feature : features) {
            identifier(feature.id(), "feature ID");
            if (!ids.add(feature.id())) {
                throw new ModelException(feature.id(), "duplicate feature ID");
            }
        }
        timelineGroups = List.copyOf(timelineGroups);
        validateTimelineGroups(features, timelineGroups);
        if (cursor < 0 || cursor > features.size()) {
            throw new IllegalArgumentException("cursor must be between 0 and " + features.size());
        }
        var savedFeatures = features;
        var savedStyles = bodyStyles;
        parameters = parameters.withPrintSetup(
                printSetup,
                bodyId -> bodyStyle(bodyId, savedFeatures, savedStyles, new HashSet<>())
                        .material());
    }

    public CadDocument withTimelineGroups(List<TimelineGroup> groups) {
        return new CadDocument(
                id,
                features,
                cursor,
                printSetup,
                parameters,
                bodyStyles,
                bodyNames,
                featureNames,
                gcode,
                printArtifacts,
                groups);
    }

    public CadDocument withPrintArtifacts(Map<String, dev.voxelbrew.api.model.printing.PrintArtifact> artifacts) {
        return new CadDocument(
                id,
                features,
                cursor,
                printSetup,
                parameters,
                bodyStyles,
                bodyNames,
                featureNames,
                gcode,
                artifacts,
                timelineGroups);
    }

    /** Complete UTF-8 jobs keyed by plate, with one element per source line. */
    public CadDocument withGcode(Map<String, List<String>> jobs) {
        return new CadDocument(
                id,
                features,
                cursor,
                printSetup,
                parameters,
                bodyStyles,
                bodyNames,
                featureNames,
                jobs,
                Map.of(),
                timelineGroups);
    }

    public List<String> activeGcode() {
        return gcode.getOrDefault(printSetup.activePlateId(), List.of());
    }

    public dev.voxelbrew.api.model.UuidGenerator uuidGenerator() {
        return parameters.uuidGenerator();
    }

    /** Display names never replace stable body identities or feature references. */
    public String bodyName(String bodyId, String fallback) {
        return bodyNames.getOrDefault(bodyId, fallback);
    }

    public String featureName(String featureId, String fallback) {
        return featureNames.getOrDefault(featureId, fallback);
    }

    /**
     * Explicit assignments win; split children inherit from their source, including through cuts.
     */
    public BodyStyle bodyStyle(String bodyId) {
        return bodyStyle(bodyId, features, bodyStyles, new HashSet<>());
    }
}

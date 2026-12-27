package dev.voxelbrew.api.model.printing;

import dev.voxelbrew.api.model.CadDocument;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;
import lombok.NonNull;

/** Applied physical build surface and optional all-layer bed target for a print setup. */
public record BedSettings(@NonNull Surface surface, Integer overrideCelsius) {
    private static final String SURFACE = "process.build-surface";
    private static final String TEMPERATURE = "process.bed-temperature";

    public enum Surface {
        GENERIC("generic"),
        SMOOTH_PEI("smooth-pei"),
        TEXTURED_PEI("textured-pei"),
        SUPERTACK("supertack"),
        HIGH_TEMP("high-temp"),
        BAMBU_3D_EFFECT("bambu-3d-effect"),
        GRAPHIC_EFFECT("graphic-effect"),
        CUSTOM("custom");

        private final String id;

        public static Surface parse(String value) {
            return Arrays.stream(values())
                    .filter(surface -> surface.id.equalsIgnoreCase(value.strip()))
                    .findFirst()
                    .orElseThrow(() -> new IllegalArgumentException("Unknown build surface: " + value));
        }

        Surface(String id) {
            this.id = id;
        }

        public String id() {
            return id;
        }
    }

    public enum Issue {
        NO_PRESET,
        CONFLICTING_PRESETS,
        OUTSIDE_PRINTER_RANGE
    }

    public record Target(int celsius, Issue issue, int maximumCelsius) {
        public int requireCelsius() {
            if (issue != null) throw new IllegalArgumentException(problem());
            return celsius;
        }

        public String problem() {
            return switch (issue) {
                case null -> "";
                case NO_PRESET ->
                    "No bed temperature preset for the selected printer, surface and filament. Enter a manual temperature.";
                case CONFLICTING_PRESETS ->
                    "Filaments have different bed temperature presets. Enter one manual temperature.";
                case OUTSIDE_PRINTER_RANGE -> "Bed temperature must be between 0 and " + maximumCelsius + " °C.";
            };
        }
    }

    public static BedSettings read(PrintSetup setup) {
        var settings = setup.workspaceSettings();
        return new BedSettings(
                Surface.parse(settings.getOrDefault(SURFACE, Surface.GENERIC.id())),
                settings.containsKey(TEMPERATURE) ? parseCelsius(settings.get(TEMPERATURE)) : null);
    }

    public static int parseCelsius(String text) {
        try {
            return Integer.parseInt(text.strip());
        } catch (NumberFormatException invalid) {
            throw new IllegalArgumentException("Enter a whole number in °C for the bed temperature.", invalid);
        }
    }

    public static int maximumCelsius(String printerId) {
        return switch (printerId) {
            case "bambu-lab-a1-mini" -> 80;
            case "bambu-lab-a1", "bambu-lab-p1s", "snapmaker-u1" -> 100;
            default -> 150;
        };
    }

    private static Integer preset(Surface surface, String printerId, String material) {
        boolean bambu = printerId.startsWith("bambu-lab-");
        boolean snapmakerU1 = printerId.equals("snapmaker-u1");
        return switch (material.toUpperCase(Locale.ROOT)) {
            case "PLA" ->
                switch (surface) {
                    case GENERIC, SMOOTH_PEI -> 60;
                    case TEXTURED_PEI -> bambu ? 65 : 60;
                    case SUPERTACK -> bambu ? 45 : null;
                    case HIGH_TEMP, BAMBU_3D_EFFECT -> bambu ? 60 : null;
                    case GRAPHIC_EFFECT -> snapmakerU1 ? 60 : null;
                    case CUSTOM -> null;
                };
            case "PETG" ->
                switch (surface) {
                    case GENERIC -> 80;
                    case SMOOTH_PEI, HIGH_TEMP -> bambu ? 70 : null;
                    case TEXTURED_PEI -> bambu ? 70 : 85;
                    case SUPERTACK, BAMBU_3D_EFFECT, GRAPHIC_EFFECT, CUSTOM -> null;
                };
            default -> null;
        };
    }

    private static Target checked(int celsius, int max) {
        return new Target(celsius, celsius < 0 || celsius > max ? Issue.OUTSIDE_PRINTER_RANGE : null, max);
    }

    public Map<String, String> applyTo(Map<String, String> settings) {
        var result = new TreeMap<>(settings);
        if (surface == Surface.GENERIC) result.remove(SURFACE);
        else result.put(SURFACE, surface.id());
        if (overrideCelsius == null) result.remove(TEMPERATURE);
        else result.put(TEMPERATURE, overrideCelsius.toString());
        return result;
    }

    public PrintSetup apply(PrintSetup setup) {
        return setup.withWorkspaceSettings(applyTo(setup.workspaceSettings()));
    }

    public Target target(CadDocument document) {
        return target(document.printSetup(), body -> document.bodyStyle(body).material());
    }

    /** Resolve the project-wide target across all virtual plates. */
    public Target target(PrintSetup setup, Function<String, String> bodyMaterial) {
        if (overrideCelsius != null) return target(setup, List.of());
        var materials = setup.plates().stream()
                .flatMap(plate -> plate.instances().stream())
                .map(instance -> instance.bodyId())
                .distinct()
                .map(bodyMaterial)
                .toList();
        return target(setup, materials);
    }

    public Target target(PrintSetup setup, List<String> materials) {
        int max = maximumCelsius(setup.printerId());
        if (surface == Surface.GRAPHIC_EFFECT) max = Math.min(max, 79);
        if (overrideCelsius != null) return checked(overrideCelsius, max);

        var candidates = (materials.isEmpty() ? List.of(setup.materialId()) : materials)
                .stream()
                        .map(material -> material.isBlank() ? setup.materialId() : material)
                        .map(material -> preset(surface, setup.printerId(), material))
                        .distinct()
                        .toList();
        if (candidates.contains(null)) return new Target(0, Issue.NO_PRESET, max);
        if (candidates.size() > 1) return new Target(0, Issue.CONFLICTING_PRESETS, max);
        return checked(candidates.getFirst(), max);
    }
}

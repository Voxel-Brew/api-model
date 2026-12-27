package dev.voxelbrew.api.model.printing;

import dev.voxelbrew.api.model.CadDocument;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;
import lombok.NonNull;

/** Physical build surface and optional all-layer bed target for a print setup. */
public record BedSettings(@NonNull Surface surface, Integer overrideCelsius, boolean custom) {
    private static final String SURFACE = "process.build-surface";
    private static final String TEMPERATURE = "process.bed-temperature";
    private static final String CUSTOM_TEMPERATURE = "process.bed-temperature-custom";

    public enum Surface {
        TEXTURED_PEI("textured-pei"),
        SMOOTH_PEI("smooth-pei"),
        SUPERTACK("supertack"),
        HIGH_TEMP("high-temp"),
        BAMBU_3D_EFFECT("bambu-3d-effect"),
        GRAPHIC_EFFECT("graphic-effect"),
        CUSTOM("custom");

        public static final Surface DEFAULT = TEXTURED_PEI;
        private final String id;

        public static Surface parse(String value) {
            String id = value.strip();
            if (id.equalsIgnoreCase("generic")) return DEFAULT;
            return Arrays.stream(values())
                    .filter(surface -> surface.id.equalsIgnoreCase(id))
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
        MISSING_CUSTOM_TEMPERATURE,
        OUTSIDE_PRINTER_RANGE
    }

    /** A null maximum means that neither the printer nor the selected surface has a documented limit. */
    public record Target(int celsius, Issue issue, Integer maximumCelsius) {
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
                case MISSING_CUSTOM_TEMPERATURE -> "Enter a custom bed temperature in °C.";
                case OUTSIDE_PRINTER_RANGE ->
                    maximumCelsius == null
                            ? "Bed temperature must be at least 0 °C."
                            : "Bed temperature must be between 0 and " + maximumCelsius + " °C.";
            };
        }
    }

    public static BedSettings read(PrintSetup setup) {
        var settings = setup.workspaceSettings();
        return new BedSettings(
                Surface.parse(settings.getOrDefault(SURFACE, Surface.DEFAULT.id())),
                settings.containsKey(TEMPERATURE) ? parseCelsius(settings.get(TEMPERATURE)) : null,
                Boolean.parseBoolean(settings.get(CUSTOM_TEMPERATURE)));
    }

    public static int parseCelsius(String text) {
        try {
            return Integer.parseInt(text.strip());
        } catch (NumberFormatException invalid) {
            throw new IllegalArgumentException("Enter a whole number in °C for the bed temperature.", invalid);
        }
    }

    private static Integer preset(Surface surface, String printerId, String material) {
        boolean bambu = printerId.startsWith("bambu-lab-");
        boolean snapmakerU1 = printerId.equals("snapmaker-u1");
        return switch (material.toUpperCase(Locale.ROOT)) {
            case "PLA" ->
                switch (surface) {
                    case SMOOTH_PEI -> 60;
                    case TEXTURED_PEI -> bambu ? 65 : 60;
                    case SUPERTACK -> bambu ? 45 : null;
                    case HIGH_TEMP, BAMBU_3D_EFFECT -> bambu ? 60 : null;
                    case GRAPHIC_EFFECT -> snapmakerU1 ? 60 : null;
                    case CUSTOM -> null;
                };
            case "PETG" ->
                switch (surface) {
                    case SMOOTH_PEI, SUPERTACK, HIGH_TEMP -> bambu ? 70 : null;
                    case TEXTURED_PEI -> bambu ? 70 : 85;
                    case BAMBU_3D_EFFECT, GRAPHIC_EFFECT, CUSTOM -> null;
                };
            case "ABS", "ASA" ->
                switch (surface) {
                    case SMOOTH_PEI, TEXTURED_PEI -> engineeringPreset(printerId, material, bambu, snapmakerU1);
                    case HIGH_TEMP -> bambu ? engineeringPreset(printerId, material, true, false) : null;
                    case SUPERTACK, BAMBU_3D_EFFECT, GRAPHIC_EFFECT, CUSTOM -> null;
                };
            case "TPU" ->
                switch (surface) {
                    case SMOOTH_PEI, TEXTURED_PEI -> bambu ? bambuTpuPreset(printerId) : standardPreset("TPU");
                    case HIGH_TEMP -> bambu ? bambuTpuPreset(printerId) : null;
                    case BAMBU_3D_EFFECT -> bambu ? 40 : null;
                    case GRAPHIC_EFFECT -> snapmakerU1 ? 45 : null;
                    case SUPERTACK, CUSTOM -> null;
                };
            default -> null;
        };
    }

    private static Integer engineeringPreset(String printerId, String material, boolean bambu, boolean snapmakerU1) {
        if (printerId.equals("bambu-lab-a1") || printerId.equals("bambu-lab-a1-mini")) return null;
        if (bambu) return material.equalsIgnoreCase("ABS") ? 90 : 100;
        if (snapmakerU1) return 100;
        return standardPreset(material);
    }

    private static int bambuTpuPreset(String printerId) {
        return switch (printerId) {
            case "bambu-lab-a1-mini" -> 30;
            case "bambu-lab-a1" -> 45;
            default -> 35;
        };
    }

    private static int standardPreset(String material) {
        return (int) PrintProfile.materialPreset(material).orElseThrow().bedTemperature();
    }

    private static Target checked(int celsius, Integer max) {
        return new Target(
                celsius, celsius < 0 || max != null && celsius > max ? Issue.OUTSIDE_PRINTER_RANGE : null, max);
    }

    public BedSettings(Surface surface, Integer overrideCelsius) {
        this(surface, overrideCelsius, false);
    }

    public BedSettings {
        custom = custom || overrideCelsius != null || surface == Surface.CUSTOM;
    }

    public Map<String, String> applyTo(Map<String, String> settings) {
        var result = new TreeMap<>(settings);
        result.put(SURFACE, surface.id());
        if (overrideCelsius == null) result.remove(TEMPERATURE);
        else result.put(TEMPERATURE, overrideCelsius.toString());
        if (custom && overrideCelsius == null && surface != Surface.CUSTOM) result.put(CUSTOM_TEMPERATURE, "true");
        else result.remove(CUSTOM_TEMPERATURE);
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
        if (custom) return target(setup, List.of());
        var materials = setup.plates().stream()
                .flatMap(plate -> plate.instances().stream())
                .map(instance -> instance.bodyId())
                .distinct()
                .map(bodyMaterial)
                .toList();
        return target(setup, materials);
    }

    public Target target(PrintSetup setup, List<String> materials) {
        // The printer catalog exports editable copies with a custom- prefix.
        String profileId = setup.printerId();
        String printerId = profileId.startsWith("custom-") ? profileId.substring("custom-".length()) : profileId;
        Integer max = BedTemperatureLimits.maximumCelsius(printerId, surface);
        if (custom) {
            return overrideCelsius == null
                    ? new Target(0, Issue.MISSING_CUSTOM_TEMPERATURE, max)
                    : checked(overrideCelsius, max);
        }

        var candidates = (materials.isEmpty() ? List.of(setup.materialId()) : materials)
                .stream()
                        .map(material -> material.isBlank() ? setup.materialId() : material)
                        .map(material -> preset(surface, printerId, material))
                        .distinct()
                        .toList();
        if (candidates.contains(null)) return new Target(0, Issue.NO_PRESET, max);
        if (candidates.size() > 1) return new Target(0, Issue.CONFLICTING_PRESETS, max);
        return checked(candidates.getFirst(), max);
    }
}

package dev.voxelbrew.api.model.printing;

import java.util.Map;
import java.util.OptionalDouble;
import java.util.TreeMap;

/** Optional print-setup override for every filament and layer. */
public record NozzleTemperature(Integer overrideCelsius) {
    public static final int MAX_CELSIUS = 300;
    private static final String KEY = "process.nozzle-temperature";

    public static NozzleTemperature read(PrintSetup setup) {
        String value = setup.workspaceSettings().get(KEY);
        return new NozzleTemperature(value == null ? null : parseCelsius(value));
    }

    public static int parseCelsius(String text) {
        try {
            return Integer.parseInt(text.strip());
        } catch (NumberFormatException invalid) {
            throw new IllegalArgumentException("Enter a whole number in °C for the nozzle temperature.", invalid);
        }
    }

    public static boolean inRange(int celsius) {
        return celsius > 0 && celsius <= MAX_CELSIUS;
    }

    public static OptionalDouble preset(String materialId) {
        var material = PrintProfile.materialPreset(materialId);
        return material.isPresent() ? OptionalDouble.of(material.get().nozzleTemperature()) : OptionalDouble.empty();
    }

    public NozzleTemperature {
        if (overrideCelsius != null && !inRange(overrideCelsius)) {
            throw new IllegalArgumentException("Nozzle temperature must be between 1 and " + MAX_CELSIUS + " °C.");
        }
    }

    public Map<String, String> applyTo(Map<String, String> settings) {
        var result = new TreeMap<>(settings);
        if (overrideCelsius == null) result.remove(KEY);
        else result.put(KEY, overrideCelsius.toString());
        return result;
    }

    public PrintSetup apply(PrintSetup setup) {
        return setup.withWorkspaceSettings(applyTo(setup.workspaceSettings()));
    }

    public double target(double preset) {
        return overrideCelsius == null ? preset : overrideCelsius;
    }
}

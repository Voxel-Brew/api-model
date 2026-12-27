package dev.voxelbrew.api.model.printing;

import dev.voxelbrew.api.model.printing.BedSettings.Surface;
import lombok.experimental.UtilityClass;

/** Operating ceilings for bundled printer profiles and identified build surfaces, in whole degrees Celsius. */
@UtilityClass
class BedTemperatureLimits {
    static Integer maximumCelsius(String printerId, Surface surface) {
        // The printer catalog exports editable copies with a custom- prefix.
        if (printerId.startsWith("custom-")) printerId = printerId.substring("custom-".length());
        Integer printer = printerLimit(printerId);
        Integer plate = plateLimit(printerId, surface);
        if (printer == null) return plate;
        if (plate == null) return printer;
        return Math.min(printer, plate);
    }

    private static Integer printerLimit(String printerId) {
        return switch (printerId) {
            case "bambu-lab-a1-mini", "bambu-lab-a2l" -> 80;
            case "bambu-lab-a1", "bambu-lab-p1p", "bambu-lab-p1s" -> 100;
            // The X1 family supports 120 °C at 110 V and 110 °C at 220 V.
            case "bambu-lab-p2s", "bambu-lab-x1", "bambu-lab-x1-carbon", "bambu-lab-x1e" -> 110;
            case "bambu-lab-h2c",
                    "bambu-lab-h2d",
                    "bambu-lab-h2d-pro",
                    "bambu-lab-h2s",
                    "bambu-lab-h3c",
                    "bambu-lab-x2d" -> 120;
            case "prusa-mini", "prusa-mini-plus" -> 100;
            case "prusa-mk2",
                    "prusa-mk2s",
                    "prusa-mk2-5",
                    "prusa-mk2-5s",
                    "prusa-xl-plus-1-tool",
                    "prusa-xl-plus-2-tool",
                    "prusa-xl-plus-5-tool" -> 115;
            case "prusa-mk3",
                    "prusa-mk3s",
                    "prusa-mk3s-plus",
                    "prusa-mk3-5",
                    "prusa-mk3-5s",
                    "prusa-mk3-9",
                    "prusa-mk3-9s",
                    "prusa-mk4",
                    "prusa-mk4s",
                    "prusa-core-one",
                    "prusa-core-one-plus",
                    "prusa-core-one-plus-gen2",
                    "prusa-core-one-plus-gen2-indx-4-tool",
                    "prusa-core-one-plus-gen2-indx-8-tool",
                    "prusa-core-one-l",
                    "prusa-core-one-l-plus",
                    "prusa-core-one-l-plus-indx-4-tool",
                    "prusa-core-one-l-plus-indx-8-tool",
                    "prusa-xl-1-tool",
                    "prusa-xl-2-tool",
                    "prusa-xl-5-tool" -> 120;
            case "prusa-pro-ht90" -> 155;
            case "snapmaker-2-0-a150" -> 110;
            case "snapmaker-2-0-a250",
                    "snapmaker-2-0-a250t",
                    "snapmaker-2-0-f250",
                    "snapmaker-j1",
                    "snapmaker-j1s",
                    "snapmaker-u1" -> 100;
            // The Artisan reaches 110 °C only in its inner zone. This target covers the full bed.
            case "snapmaker-original",
                    "snapmaker-2-0-a350",
                    "snapmaker-2-0-a350t",
                    "snapmaker-2-0-f350",
                    "snapmaker-artisan",
                    "snapmaker-artisan-premium" -> 80;
            default -> null;
        };
    }

    private static Integer plateLimit(String printerId, Surface surface) {
        return switch (surface) {
            case GRAPHIC_EFFECT -> 79;
            case BAMBU_3D_EFFECT -> 65;
            case HIGH_TEMP, SUPERTACK -> 120;
            case SMOOTH_PEI -> smoothPeiLimit(printerId);
            case TEXTURED_PEI -> printerId.startsWith("bambu-lab-") ? 180 : null;
            case GENERIC, CUSTOM -> null;
        };
    }

    private static Integer smoothPeiLimit(String printerId) {
        if (printerId.startsWith("bambu-lab-")) return 120;
        return switch (printerId) {
            case "snapmaker-u1" -> 104;
            case "snapmaker-artisan", "snapmaker-artisan-premium" -> 80;
            default -> null;
        };
    }
}

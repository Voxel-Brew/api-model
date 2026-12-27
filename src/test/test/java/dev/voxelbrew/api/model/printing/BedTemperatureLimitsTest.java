package dev.voxelbrew.api.model.printing;

import static dev.voxelbrew.api.model.printing.BedSettings.Surface.*;
import static org.assertj.core.api.Assertions.*;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class BedTemperatureLimitsTest {
    private static PrintSetup setup(String printerId) {
        var empty = PrintSetup.empty();
        return empty.withProfile(empty.backendId(), printerId, empty.materialId(), empty.process());
    }

    @Test
    void texturedPeiReplacesTheLegacyGenericSurfaceAndKeepsManualTemperatures() {
        var printer = setup("bambu-lab-a1-mini");
        var defaults = BedSettings.read(printer);
        assertThat(defaults.surface()).isEqualTo(TEXTURED_PEI);
        assertThat(defaults.target(printer, List.of()).requireCelsius()).isEqualTo(65);
        var legacy = printer.withWorkspaceSettings(
                Map.of("process.build-surface", "generic", "process.bed-temperature", "48"));
        var bed = BedSettings.read(legacy);
        assertThat(bed.surface()).isEqualTo(TEXTURED_PEI);
        assertThat(bed.target(legacy, List.of()).requireCelsius()).isEqualTo(48);
        assertThat(bed.apply(legacy).workspaceSettings()).containsEntry("process.build-surface", "textured-pei");
    }

    @ParameterizedTest
    @CsvSource({
        "bambu-lab-a1-mini,80",
        "bambu-lab-a2l,80",
        "bambu-lab-p1s,100",
        "bambu-lab-x1-carbon,110",
        "bambu-lab-h2d,120",
        "prusa-mini-plus,100",
        "prusa-mk4s,120",
        "prusa-xl-plus-5-tool,115",
        "prusa-pro-ht90,155",
        "snapmaker-artisan,80",
        "snapmaker-u1,100",
        "snapmaker-2-0-f250,100",
        "custom-snapmaker-u1,100"
    })
    void namedAndExportedProfilesUseTheirOwnPrinterLimit(String printerId, int maximum) {
        var setup = setup(printerId);
        assertThat(new BedSettings(TEXTURED_PEI, maximum)
                        .target(setup, List.of())
                        .requireCelsius())
                .isEqualTo(maximum);
        assertThat(new BedSettings(TEXTURED_PEI, maximum + 1)
                        .target(setup, List.of())
                        .issue())
                .isEqualTo(BedSettings.Issue.OUTSIDE_PRINTER_RANGE);
    }

    @Test
    void superTackUsesDifferentPresetsForPlaAndPetgOnAnExportedBambuProfile() {
        var printer = setup("custom-bambu-lab-a1-mini");
        var bed = new BedSettings(SUPERTACK, null);
        assertThat(bed.target(printer, List.of("PLA"))).isEqualTo(new BedSettings.Target(45, null, 80));
        assertThat(bed.target(printer, List.of("PETG"))).isEqualTo(new BedSettings.Target(70, null, 80));
        assertThat(bed.target(printer, List.of("PLA", "PETG")).issue())
                .isEqualTo(BedSettings.Issue.CONFLICTING_PRESETS);
    }

    @Test
    void customTemperatureUsesTheLowerKnownLimitAndRetainsItsPhysicalSurface() {
        var setup = setup("snapmaker-u1");
        var emptyCustom = new BedSettings(GRAPHIC_EFFECT, null, true);
        var saved = emptyCustom.apply(setup);
        var restored = BedSettings.read(saved);
        assertThat(restored).isEqualTo(emptyCustom);
        var pending = restored.target(saved, List.of());
        assertThat(pending.issue()).isEqualTo(BedSettings.Issue.MISSING_CUSTOM_TEMPERATURE);
        assertThat(pending.maximumCelsius()).isEqualTo(79);
        assertThat(new BedSettings(GRAPHIC_EFFECT, 79).target(saved, List.of()).requireCelsius())
                .isEqualTo(79);
        assertThat(new BedSettings(GRAPHIC_EFFECT, 80).target(saved, List.of()).issue())
                .isEqualTo(BedSettings.Issue.OUTSIDE_PRINTER_RANGE);
        assertThat(new BedSettings(HIGH_TEMP, 80)
                        .target(setup("bambu-lab-a1-mini"), List.of())
                        .maximumCelsius())
                .isEqualTo(80);
    }

    @Test
    void unknownPrinterUsesKnownPlateLimitWithoutInventingItsOwn() {
        var custom = setup("user-printer");
        assertThat(new BedSettings(TEXTURED_PEI, 151).target(custom, List.of()).maximumCelsius())
                .isNull();
        assertThat(new BedSettings(TEXTURED_PEI, 151).target(custom, List.of()).requireCelsius())
                .isEqualTo(151);
        assertThat(new BedSettings(TEXTURED_PEI, -1).target(custom, List.of()).issue())
                .isEqualTo(BedSettings.Issue.OUTSIDE_PRINTER_RANGE);
        assertThat(new BedSettings(BAMBU_3D_EFFECT, 66)
                        .target(custom, List.of())
                        .maximumCelsius())
                .isEqualTo(65);
        assertThat(new BedSettings(BAMBU_3D_EFFECT, 66)
                        .target(custom, List.of())
                        .issue())
                .isEqualTo(BedSettings.Issue.OUTSIDE_PRINTER_RANGE);
    }
}

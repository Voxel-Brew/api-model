package dev.voxelbrew.api.model.printing;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class PrintProfileTest {
    @ParameterizedTest
    @CsvSource({"abs, ABS, 255, 100", "asa, ASA, 260, 105", "tpu, TPU, 235, 60"})
    void filamentPresetsResolveFromProjectMaterialIds(String input, String canonicalId, int nozzle, int bed) {
        var defaults = PrintSetup.empty();
        var setup = defaults.withProfile(defaults.backendId(), defaults.printerId(), input, defaults.process());
        var material = PrintProfile.resolve(setup).material();
        assertThat(material.id()).isEqualTo(canonicalId);
        assertThat(material.nozzleTemperature()).isEqualTo(nozzle);
        assertThat(material.bedTemperature()).isEqualTo(bed);
        assertThat(NozzleTemperature.preset(input)).hasValue(nozzle);
    }
}

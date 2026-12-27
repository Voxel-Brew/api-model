package dev.voxelbrew.api.model.parameters;

import static org.assertj.core.api.Assertions.assertThat;

import dev.voxelbrew.api.model.printing.NozzleTemperature;
import dev.voxelbrew.api.model.printing.PrintSetup;
import org.junit.jupiter.api.Test;

class BuiltinParametersTest {
    @Test
    void nozzleTemperatureFollowsTheOverrideAndThenTheSelectedFilamentPreset() {
        String key = "vb.slicer.nozzle_temperature";
        var parameters = ParameterSet.empty().put("target", ParameterUnit.NUMBER, "$" + key, "");
        assertThat(BuiltinParameters.isString(key)).isFalse();
        assertThat(parameters.allParameters())
                .extracting(ParameterSet.Parameter::name)
                .contains(key);
        assertThat(parameters.value("target", ParameterUnit.NUMBER)).isEqualTo(210);

        var setup = PrintSetup.empty();
        var petg = setup.withProfile(setup.backendId(), setup.printerId(), "PETG", setup.process());
        parameters = parameters.withPrintSetup(petg);
        assertThat(parameters.value("target", ParameterUnit.NUMBER)).isEqualTo(240);
        var manual = new NozzleTemperature(230).apply(petg);
        assertThat(parameters.withPrintSetup(manual).value("target", ParameterUnit.NUMBER))
                .isEqualTo(230);
        assertThat(parameters
                        .withPrintSetup(manual)
                        .withPrintSetup(new NozzleTemperature(null).apply(manual))
                        .value("target", ParameterUnit.NUMBER))
                .isEqualTo(240);
    }
}

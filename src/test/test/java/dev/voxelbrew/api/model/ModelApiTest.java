package dev.voxelbrew.api.model;

import static org.assertj.core.api.Assertions.*;

import dev.voxelbrew.api.model.mesh.MeshOptions;
import dev.voxelbrew.api.model.parameters.BuiltinParameters;
import dev.voxelbrew.api.model.parameters.ParameterSet;
import dev.voxelbrew.api.model.parameters.ParameterUnit;
import dev.voxelbrew.api.model.printing.BedSettings;
import dev.voxelbrew.api.model.printing.ManufacturingModel;
import dev.voxelbrew.api.model.printing.PrintProfile;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ModelApiTest {
    @Test
    void slicerQuantitiesFollowTheDocumentSnapshot() {
        var base = CadDocument.empty();
        var changed = new CadDocument(
                base.id(), base.features(), base.cursor(), base.printSetup().withNozzle(0.8), base.parameters());
        var unit = dev.voxelbrew.api.model.parameters.ParameterUnit.MM;
        var parameters = changed.parameters().put("wall", unit, "$vb.slicer.nozzle_diameter * $vb.slicer.walls", "");
        assertThat(parameters.value("wall", unit)).isEqualTo(1.6);
        assertThat(base.parameters().value("$vb.slicer.nozzle_diameter", unit)).isEqualTo(0.4);
        assertThat(parameters.value("$vb.slicer.layer_height", unit)).isEqualTo(0.2);
        assertThat(parameters.allParameters())
                .filteredOn(p -> p.name().equals("vb.slicer.nozzle_diameter"))
                .singleElement()
                .satisfies(p -> assertThat(p.unit()).isEqualTo(unit));
        assertThat(BuiltinParameters.isString("vb.slicer.nozzle_diameter")).isFalse();
        assertThatThrownBy(() -> parameters.remove("vb.slicer.layer_height"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void bedTemperatureBuiltInUsesMaterialOnAnyPlateAndTracksCustomTargets() {
        String parameter = "vb.slicer.bed_temperature";
        String reference = "$" + parameter;
        var defaults = CadDocument.empty();
        var setup = defaults.printSetup()
                .addPlate("extra")
                .withInstances(List.of(new BodyInstance("part", "body", Transform.IDENTITY)))
                .selectPlate(defaults.printSetup().activePlateId());
        var styles = Map.of("body", new BodyStyle("PETG", BodyStyle.DEFAULT.color()));
        var automatic = new CadDocument("bed", List.of(), 0, setup, ParameterSet.empty(), styles);
        assertThat(automatic.parameters().value(reference, ParameterUnit.NUMBER))
                .isEqualTo(80);
        assertThat(automatic.parameters().allParameters())
                .anyMatch(row -> row.name().equals(parameter));
        assertThat(BuiltinParameters.isString(parameter)).isFalse();
        assertThat(defaults.parameters().value(reference, ParameterUnit.NUMBER)).isEqualTo(60);

        var manual = new BedSettings(BedSettings.Surface.CUSTOM, 0).apply(setup);
        var custom = new CadDocument("bed", List.of(), 0, manual, automatic.parameters(), styles);
        assertThat(custom.parameters().value(reference, ParameterUnit.NUMBER)).isZero();
        assertThat(automatic.parameters().value(reference, ParameterUnit.NUMBER))
                .isEqualTo(80);

        var missing = new BedSettings(BedSettings.Surface.CUSTOM, null).apply(setup);
        var unresolved = new CadDocument("bed", List.of(), 0, missing, custom.parameters(), styles);
        assertThat(unresolved.parameters().allParameters())
                .noneMatch(row -> row.name().equals(parameter));
        assertThatThrownBy(() -> unresolved.parameters().value(reference, ParameterUnit.NUMBER))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(unresolved.parameters().value("$vb.slicer.walls", ParameterUnit.NUMBER))
                .isEqualTo(2);
    }

    @Test
    void customBuildVolumeResolvesAndRejectsInvalidDimensions() {
        var setup = CadDocument.empty().printSetup();
        var custom = setup.withProfile(
                setup.backendId(),
                PrintProfile.rectangularPrinterId(250, 220, 300),
                setup.materialId(),
                setup.process());
        var printer = PrintProfile.resolve(custom).printer();
        assertThat(printer.bed().get(2)).isEqualTo(new PrintProfile.Point(250, 220));
        assertThat(printer.usableHeight()).isEqualTo(300);
        assertThat(PrintProfile.resolve(setup).printer().usableHeight()).isEqualTo(200);
        for (double value : new double[] {0, -1, Double.NaN, Double.POSITIVE_INFINITY, 10001}) {
            assertThatThrownBy(() -> PrintProfile.rectangularPrinterId(value, 200, 200))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Test
    void createsDocumentAndDetachedManufacturingValuesWithoutApplicationModules() {
        var document = CadDocument.empty();
        assertThat(document.cursor()).isEqualTo(0);
        assertThat(document.uuidGenerator().next())
                .isNotEqualTo(document.uuidGenerator().next());
        var model = new ManufacturingModel(
                document.id(),
                "revision",
                document.printSetup(),
                PrintProfile.resolve(document.printSetup()),
                Map.of());
        assertThat(model.documentId()).isEqualTo(document.id());
        assertThat(model.instances().isEmpty()).isTrue();
        assertThatThrownBy(() -> model.mesh("missing")).isInstanceOf(IllegalArgumentException.class);
        assertThat(MeshOptions.DEFAULT).isNotNull();
        assertThat(new BuiltinParameters().value("vb.version")).isEqualTo("0.0.0");
    }

    @Test
    void projectLocationHandlesFilesystemRoot() {
        Path root = Path.of("").toAbsolutePath().getRoot();
        var parameters = new BuiltinParameters();
        parameters.projectPath(root);

        assertThat(parameters.value("vb.project.path")).isEqualTo(root.toString());
        assertThat(parameters.value("vb.project.folder")).isEqualTo("");
        assertThat(parameters.value("vb.project.filename")).isEqualTo("");
    }

    @Test
    void documentIdentifiersRemainMonotonicAndRejectOverflow() {
        var ids = new UuidGenerator(7);
        assertThat(ids.next()).isEqualTo(7);
        assertThat(ids.nextValue()).isEqualTo(8);
        assertThatThrownBy(() -> new UuidGenerator(0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new UuidGenerator(Long.MAX_VALUE).next()).isInstanceOf(IllegalStateException.class);
    }
}

package ch.sthomas.hack.start.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import ch.sthomas.hack.start.model.feature.BaseFeatureCollection;
import ch.sthomas.hack.start.model.points.TimeNumericStatData;
import ch.sthomas.hack.start.model.product.ModisProduct;
import ch.sthomas.hack.start.service.geo.GridCoverageService;

import org.geotools.coverage.grid.GridCoverage2D;
import org.geotools.coverage.grid.GridCoverageFactory;
import org.geotools.geometry.jts.ReferencedEnvelope;
import org.geotools.referencing.crs.DefaultGeographicCRS;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.awt.image.BandedSampleModel;
import java.awt.image.DataBuffer;
import java.awt.image.Raster;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

class ModisDataServiceTest {

    @TempDir private Path output;

    private final GeoService geoService = mock(GeoService.class);
    private final GridCoverageService gridCoverageService = mock(GridCoverageService.class);
    private ModisDataService service;

    @BeforeEach
    void createService() throws Exception {
        service =
                new ModisDataService(
                        "",
                        "",
                        "",
                        "",
                        output.toString(),
                        geoService,
                        gridCoverageService,
                        JsonMapper.shared());
    }

    /** All years together do not fit into the heap in production. */
    @Test
    void savesEachYearBeforeItLoadsTheNext() throws Exception {
        final var filesSavedBefore = new ArrayList<Integer>();
        when(geoService.getTif(any())).thenReturn(mock(GridCoverage2D.class));
        when(gridCoverageService.simplifyGrid(any())).thenReturn(grid -> grid);
        when(gridCoverageService.vectorize(any()))
                .thenAnswer(
                        invocation -> {
                            filesSavedBefore.add(output.toFile().list().length);
                            return new BaseFeatureCollection().setFeatures(List.of());
                        });

        service.loadAndSaveData(ModisProduct.GP);

        final var years = (int) service.dataYearsStream().count();
        assertEquals(IntStream.range(0, years).boxed().toList(), filesSavedBefore);
    }

    /** The pixel types and the values for missing data are those of the real files. */
    @Test
    void summarizesEveryProductWithoutTheMissingPixels() throws Exception {
        when(geoService.getTif(any()))
                .thenAnswer(
                        invocation -> {
                            final var file = invocation.getArgument(0, Path.class).toString();
                            if (file.endsWith("LCT.tif")) {
                                return grid(DataBuffer.TYPE_BYTE, 0, 10, 16);
                            }
                            return file.endsWith("_GP.tif")
                                    ? grid(DataBuffer.TYPE_USHORT, 200, 40000, 65533, 65535)
                                    : grid(DataBuffer.TYPE_FLOAT, 1.5, 0, -Float.MAX_VALUE);
                        });

        service.loadSpacialAggregatedData();

        final var growth = new TimeNumericStatData(40000, 200, 20100, 2);
        final var others = new TimeNumericStatData(1.5, 0, 0.75, 2);
        assertEquals(ModisProduct.values().length, output.toFile().list().length);
        assertEquals(growth, summaryOf2023("gp"));
        assertEquals(growth, summaryOf2023("gp_simplified"));
        assertEquals(others, summaryOf2023("population_density"));
        assertEquals(others, summaryOf2023("climate_precipitation"));
    }

    private TimeNumericStatData summaryOf2023(final String product) {
        return JsonMapper.shared()
                .readValue(
                        output.resolve("aggregated-" + product + ".json").toFile(),
                        new TypeReference<Map<Integer, TimeNumericStatData>>() {})
                .get(2023);
    }

    private static GridCoverage2D grid(final int pixelType, final double... pixels) {
        final var raster =
                Raster.createWritableRaster(
                        new BandedSampleModel(pixelType, pixels.length, 1, 1), null);
        raster.setPixels(0, 0, pixels.length, 1, pixels);
        return new GridCoverageFactory()
                .create(
                        "test",
                        raster,
                        new ReferencedEnvelope(0, 1, 0, 1, DefaultGeographicCRS.WGS84));
    }
}

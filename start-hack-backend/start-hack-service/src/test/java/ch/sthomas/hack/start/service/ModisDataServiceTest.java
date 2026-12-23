package ch.sthomas.hack.start.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import ch.sthomas.hack.start.model.feature.BaseFeatureCollection;
import ch.sthomas.hack.start.model.product.ModisProduct;
import ch.sthomas.hack.start.service.geo.GridCoverageService;

import org.geotools.coverage.grid.GridCoverage2D;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.json.JsonMapper;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

class ModisDataServiceTest {

    @TempDir private Path output;

    /** All years together do not fit into the heap in production. */
    @Test
    void savesEachYearBeforeItLoadsTheNext() throws Exception {
        final var geoService = mock(GeoService.class);
        final var gridCoverageService = mock(GridCoverageService.class);
        final var filesSavedBefore = new ArrayList<Integer>();
        when(geoService.getTif(any())).thenReturn(mock(GridCoverage2D.class));
        when(gridCoverageService.simplifyGrid(any())).thenReturn(grid -> grid);
        when(gridCoverageService.vectorize(any()))
                .thenAnswer(
                        invocation -> {
                            filesSavedBefore.add(output.toFile().list().length);
                            return new BaseFeatureCollection().setFeatures(List.of());
                        });
        final var service =
                new ModisDataService(
                        "",
                        "",
                        "",
                        "",
                        output.toString(),
                        geoService,
                        gridCoverageService,
                        JsonMapper.shared());

        service.loadAndSaveData(ModisProduct.GP);

        final var years = (int) service.dataYearsStream().count();
        assertEquals(IntStream.range(0, years).boxed().toList(), filesSavedBefore);
    }
}

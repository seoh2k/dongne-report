package io.github.seoh2k.dongnereport.facility;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import io.github.seoh2k.dongnereport.common.GeoPoint;
import io.github.seoh2k.dongnereport.common.NotFoundException;

class TransitReportServiceTest {

    private static final Instant NOW = Instant.parse("2026-11-26T00:00:00Z");

    private final FakeRepository repository = new FakeRepository();
    private final TransitReportService service =
            new TransitReportService(repository, Clock.fixed(NOW, ZoneOffset.UTC));

    @Test
    void groupsLinesOfSameStationAndKeepsTwoStations() {
        repository.stationRows = List.of(
                row("금정역", "4호선", 800),
                row("금정역", "1호선", 820),
                row("산본역", "4호선", 1200),
                row("금정역", "4호선", 1300),
                row("수리산역", "4호선", 1900));

        TransitReport report = service.get(1);

        assertThat(report.stations()).hasSize(2);
        TransitReport.Station first = report.stations().get(0);
        assertThat(first.name()).isEqualTo("금정역");
        assertThat(first.lines()).containsExactly("4호선", "1호선");
        assertThat(first.distanceM()).isEqualTo(800);
        assertThat(report.stations().get(1).name()).isEqualTo("산본역");
        assertThat(repository.stationRadius).isEqualTo(2000);
    }

    @Test
    void summarizesBusStopsWithin500mSeenInLast60Days() {
        repository.stops = List.of(
                new TransitReport.Stop("가", 88, 37.1, 126.1),
                new TransitReport.Stop("나", 240, 37.1, 126.1));

        TransitReport report = service.get(1);

        assertThat(report.bus().countWithin500m()).isEqualTo(2);
        assertThat(report.bus().nearestDistanceM()).isEqualTo(88);
        assertThat(repository.busRadius).isEqualTo(500);
        assertThat(repository.busSince).isEqualTo(Instant.parse("2026-09-27T00:00:00Z"));
    }

    @Test
    void noStopsMeansNullNearest() {
        TransitReport report = service.get(1);

        assertThat(report.bus().countWithin500m()).isZero();
        assertThat(report.bus().nearestDistanceM()).isNull();
    }

    @Test
    void withoutLocationReportsNotLocatedButKeepsBaseDates() {
        repository.location = Optional.empty();

        TransitReport report = service.get(1);

        assertThat(report.located()).isFalse();
        assertThat(report.stations()).isEmpty();
        assertThat(report.stationBaseDate()).isEqualTo(LocalDate.of(2024, 12, 31));
        assertThat(repository.stationRadius).isNull();
    }

    @Test
    void unknownComplexIsNotFound() {
        repository.exists = false;

        assertThatThrownBy(() -> service.get(999)).isInstanceOf(NotFoundException.class);
    }

    private static TransitReportRepository.StationRow row(String name, String line, int distance) {
        return new TransitReportRepository.StationRow(name, line, distance, 37.37, 126.94);
    }

    private static class FakeRepository implements TransitReportRepository {
        LocalDate busBaseDateNear;

        boolean exists = true;
        Optional<GeoPoint> location = Optional.of(new GeoPoint(37.3557, 126.9466));
        List<StationRow> stationRows = List.of();
        List<TransitReport.Stop> stops = List.of();
        Integer stationRadius;
        Integer busRadius;
        Instant busSince;

        @Override
        public boolean groupExists(long groupId) {
            return exists;
        }

        @Override
        public Optional<GeoPoint> findGroupLocation(long groupId) {
            return location;
        }

        @Override
        public List<StationRow> findStations(GeoPoint origin, int radiusM, int limit) {
            stationRadius = radiusM;
            return stationRows;
        }

        @Override
        public List<TransitReport.Stop> findBusStops(GeoPoint origin, int radiusM, Instant since) {
            busRadius = radiusM;
            busSince = since;
            return stops;
        }

        @Override
        public Optional<LocalDate> findStationBaseDate() {
            return Optional.of(LocalDate.of(2024, 12, 31));
        }

        @Override
        public Optional<LocalDate> findBusBaseDate(Instant since) {
            return Optional.of(LocalDate.of(2026, 11, 2));
        }

        @Override
        public Optional<LocalDate> findBusBaseDateNear(GeoPoint origin, int radiusM, Instant since) {
            return Optional.ofNullable(busBaseDateNear);
        }
    }
}

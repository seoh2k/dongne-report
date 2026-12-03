package io.github.seoh2k.dongnereport.facility;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import io.github.seoh2k.dongnereport.common.GeoPoint;
import io.github.seoh2k.dongnereport.common.NotFoundException;

class AmenityReportServiceTest {

    private final FakeRepository repository = new FakeRepository();
    private final AmenityReportService service = new AmenityReportService(repository);

    @Test
    void sumsCountsAndSplitsSpecialties() {
        repository.counts = List.of(
                new AmenityReportRepository.CountRow(AmenityKind.CLINIC, "Q10201", 3),
                new AmenityReportRepository.CountRow(AmenityKind.CLINIC, "Q10210", 2),
                new AmenityReportRepository.CountRow(AmenityKind.CLINIC, "Q10103", 1),
                new AmenityReportRepository.CountRow(AmenityKind.CLINIC, "Q10211", 4),
                new AmenityReportRepository.CountRow(AmenityKind.PHARMACY, "G21501", 2));
        repository.nearest.put(AmenityKind.PHARMACY,
                new AmenityReport.Place("가약국", null, null, 80, 37.35, 126.94));

        AmenityReport report = service.get(1);

        assertThat(report.located()).isTrue();
        assertThat(report.clinic().countWithin500m()).isEqualTo(10);
        assertThat(report.clinic().specialties()).containsExactly(
                new AmenityReport.Specialty("INTERNAL_PEDIATRIC", 3),
                new AmenityReport.Specialty("ENT", 0),
                new AmenityReport.Specialty("DENTAL", 3));
        assertThat(report.pharmacy().countWithin500m()).isEqualTo(2);
        assertThat(report.pharmacy().nearest().name()).isEqualTo("가약국");
        assertThat(report.pharmacy().specialties()).isEmpty();
        assertThat(report.convenience().countWithin500m()).isZero();
        assertThat(report.convenience().nearest()).isNull();
        assertThat(report.storeBaseDate()).isEqualTo(LocalDate.of(2026, 9, 30));
        assertThat(report.parkBaseDate()).isNull();
    }

    @Test
    void complexWithoutLocationHasEmptyCategories() {
        repository.location = Optional.empty();

        AmenityReport report = service.get(1);

        assertThat(report.located()).isFalse();
        assertThat(report.clinic()).isEqualTo(AmenityReport.Category.empty());
        assertThat(report.storeBaseDate()).isEqualTo(LocalDate.of(2026, 9, 30));
    }

    @Test
    void unknownComplexIsNotFound() {
        repository.exists = false;

        assertThatThrownBy(() -> service.get(1)).isInstanceOf(NotFoundException.class);
    }

    private static class FakeRepository implements AmenityReportRepository {

        boolean exists = true;
        Optional<GeoPoint> location = Optional.of(new GeoPoint(37.35, 126.94));
        List<CountRow> counts = List.of();
        final Map<AmenityKind, AmenityReport.Place> nearest = new EnumMap<>(AmenityKind.class);

        @Override
        public boolean groupExists(long groupId) {
            return exists;
        }

        @Override
        public Optional<GeoPoint> findGroupLocation(long groupId) {
            return location;
        }

        @Override
        public List<CountRow> countWithin(GeoPoint origin, int radiusM) {
            return counts;
        }

        @Override
        public Map<AmenityKind, AmenityReport.Place> findNearest(GeoPoint origin, int radiusM) {
            return nearest;
        }

        @Override
        public Map<AmenitySource, LocalDate> findBaseDates() {
            return Map.of(AmenitySource.STORE, LocalDate.of(2026, 9, 30));
        }
    }
}

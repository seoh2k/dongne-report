package io.github.seoh2k.dongnereport.facility;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import io.github.seoh2k.dongnereport.common.GeoPoint;
import io.github.seoh2k.dongnereport.common.NotFoundException;

class SchoolReportServiceTest {

    private final FakeRepository repository = new FakeRepository();
    private final SchoolReportService service = new SchoolReportService(repository);

    @Test
    void splitsRowsByLevelAndAsksForTwoWithin2km() {
        repository.rows = List.of(
                new SchoolReportRepository.Row(SchoolLevel.ELEMENTARY, "가초", 300, 37.1, 126.1),
                new SchoolReportRepository.Row(SchoolLevel.ELEMENTARY, "나초", 650, 37.2, 126.2),
                new SchoolReportRepository.Row(SchoolLevel.HIGH, "가고", 1200, 37.3, 126.3));

        SchoolReport report = service.get(1);

        assertThat(repository.radius).isEqualTo(2000);
        assertThat(repository.perLevel).isEqualTo(2);
        assertThat(report.located()).isTrue();
        assertThat(report.elementary()).extracting(SchoolReport.NearbySchool::name).containsExactly("가초", "나초");
        assertThat(report.middle()).isEmpty();
        assertThat(report.high()).extracting(SchoolReport.NearbySchool::distanceM).containsExactly(1200);
        assertThat(report.baseDate()).isEqualTo(LocalDate.of(2026, 3, 20));
    }

    @Test
    void withoutComplexLocationReportsNotLocated() {
        repository.location = Optional.empty();

        SchoolReport report = service.get(1);

        assertThat(report.located()).isFalse();
        assertThat(report.elementary()).isEmpty();
        assertThat(repository.radius).isNull();
    }

    @Test
    void unknownComplexIsNotFound() {
        repository.exists = false;

        assertThatThrownBy(() -> service.get(999)).isInstanceOf(NotFoundException.class);
    }

    private static class FakeRepository implements SchoolReportRepository {
        boolean exists = true;
        Optional<GeoPoint> location = Optional.of(new GeoPoint(37.3557, 126.9466));
        List<Row> rows = List.of();
        Integer radius;
        Integer perLevel;

        @Override
        public boolean groupExists(long groupId) {
            return exists;
        }

        @Override
        public Optional<GeoPoint> findGroupLocation(long groupId) {
            return location;
        }

        @Override
        public List<Row> findNearby(GeoPoint origin, int radiusM, int perLevel) {
            this.radius = radiusM;
            this.perLevel = perLevel;
            return rows;
        }

        @Override
        public Optional<LocalDate> findBaseDate() {
            return Optional.of(LocalDate.of(2026, 3, 20));
        }
    }
}

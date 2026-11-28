package io.github.seoh2k.dongnereport.complex;

import java.util.List;

/**
 * 지도 범위 조회 결과(결정 009). 범위 안 단지가 적으면 complexes에 하나씩, 많으면 clusters에 묶어서 담는다.
 * 묶었을 때도 한 칸에 단지가 하나뿐이면 complexes로 보낸다.
 */
public record ComplexMapView(List<ComplexPoint> complexes, List<ComplexCluster> clusters) {

    public ComplexMapView {
        complexes = List.copyOf(complexes);
        clusters = List.copyOf(clusters);
    }
}

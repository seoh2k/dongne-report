package io.github.seoh2k.dongnereport.complex;

/** 지도를 축소했을 때 가까운 단지를 묶은 숫자 하나. 위치는 묶인 단지들의 가운데다. */
public record ComplexCluster(int count, double lat, double lng) {
}

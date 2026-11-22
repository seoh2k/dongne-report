package io.github.seoh2k.dongnereport.trade;

/** 한 달치 저장 결과 */
public record MonthSaveResult(int received, int inserted, int updated, int unchanged, int skipped) {

    public int saved() {
        return inserted + updated + unchanged;
    }
}

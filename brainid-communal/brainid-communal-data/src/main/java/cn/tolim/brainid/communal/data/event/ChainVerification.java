package cn.tolim.brainid.communal.data.event;

public record ChainVerification(
        boolean valid,
        long checked,
        String firstBrokenId,
        Long firstBrokenSeq,
        String expectedHash,
        String actualHash,
        String expectedPreviousHash,
        String actualPreviousHash) {
}
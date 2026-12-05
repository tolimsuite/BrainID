package cn.tolim.brainid.mgpt.support;

public record PageWindow(int page, int size) {

    private static final int DEFAULT_SIZE = 20;
    private static final int MAX_SIZE = 100;

    public static PageWindow of(Integer page, Integer size) {
        int normalizedPage = page == null || page < 1 ? 1 : page;
        int normalizedSize = size == null || size < 1
                ? DEFAULT_SIZE : Math.min(size, MAX_SIZE);
        return new PageWindow(normalizedPage, normalizedSize);
    }

    public int offset() {
        return (page - 1) * size;
    }

    public int totalPages(long records) {
        return (int) ((records + size - 1) / size);
    }
}
package cn.tolim.brainid.communal.data.jpa.entity;

import java.util.List;

public class JpaPageResults<T> {

    private int page;
    private int total;
    private int totalPage;
    private Long records = 0L;
    private List<T> rows;

    public JpaPageResults() {
    }

    public JpaPageResults(int currentPage, int pageResults, Long recordsCount) {
        pageCount(currentPage, pageResults, recordsCount);
    }

    public JpaPageResults(int currentPage, int pageResults, Long recordsCount, List<T> rows) {
        pageCount(currentPage, pageResults, recordsCount);
        this.rows = rows;
    }

    public JpaPageResults(int currentPage, int pageResults, Integer recordsCount, List<T> rows) {
        pageCount(currentPage, pageResults, recordsCount);
        this.rows = rows;
    }

    public JpaPageResults(int currentPage, int pageResults, int totalPage, Long recordsCount, List<T> rows) {
        pageCount(currentPage, pageResults, recordsCount);
        this.total = totalPage;
        this.rows = rows;
    }

    public JpaPageResults(int currentPage, int pageResults, int totalPage, Integer recordsCount, List<T> rows) {
        pageCount(currentPage, pageResults, recordsCount);
        this.total = totalPage;
        this.rows = rows;
    }

    public void pageCount(int currentPage, int pageResults, Long recordsCount) {
        if (pageResults <= 0) {
            throw new IllegalArgumentException("pageResults must be positive: " + pageResults);
        }
        if (recordsCount == null || recordsCount < 0) {
            throw new IllegalArgumentException("recordsCount must not be negative: " + recordsCount);
        }
        this.page = currentPage;
        this.records = recordsCount;
        this.totalPage = (int) (recordsCount % pageResults == 0
                ? recordsCount / pageResults
                : recordsCount / pageResults + 1);
    }

    public void pageCount(int currentPage, int pageResults, Integer recordsCount) {
        if (recordsCount == null) {
            throw new IllegalArgumentException("recordsCount must not be null");
        }
        pageCount(currentPage, pageResults, Long.valueOf(recordsCount));
    }

    public static Integer parseRecords(List<?> resultsList) {
        return resultsList == null ? 0 : resultsList.size();
    }

    public static Integer parseCount(Object totalCount) {
        if (totalCount == null) {
            throw new IllegalArgumentException("totalCount must not be null");
        }
        return Integer.parseInt(totalCount.toString());
    }

    public int getPage() {
        return page;
    }

    public void setPage(int page) {
        this.page = page;
    }

    public int getTotal() {
        return total;
    }

    public void setTotal(int total) {
        this.total = total;
    }

    public int getTotalPage() {
        return totalPage;
    }

    public void setTotalPage(int totalPage) {
        this.totalPage = totalPage;
    }

    public Long getRecords() {
        return records;
    }

    public void setRecords(Long records) {
        this.records = records;
    }

    public List<T> getRows() {
        return rows;
    }

    public void setRows(List<T> rows) {
        this.rows = rows;
    }
}

package cn.tolim.brainid.communal.data.jpa.entity;

import cn.tolim.brainid.communal.core.id.generator.IdGeneratorFactory;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.Transient;

public class JpaPage {

    private static final int DEFAULT_PAGE_SIZE = 20;
    private static final int MAX_PAGE_SIZE = 500;

    @JsonIgnore
    @Transient
    private String pageSelectId;

    @JsonIgnore
    @Transient
    private boolean pageable;

    @JsonIgnore
    @Transient
    private int pageSize = DEFAULT_PAGE_SIZE;

    @JsonIgnore
    @Transient
    private int pageNumber = 1;

    @JsonIgnore
    @Transient
    private String sortOrder;

    @JsonIgnore
    @Transient
    private String sortKey;

    @JsonIgnore
    @Transient
    private String orderBy;

    @JsonIgnore
    @Transient
    private int rows;

    @JsonIgnore
    @Transient
    private int startRow;

    @JsonIgnore
    @Transient
    private int endRow;

    public JpaPage() {
    }

    public JpaPage(int pageNumber) {
        setPageNumber(pageNumber);
        this.pageable = true;
    }

    public JpaPage(int pageNumber, int pageSize) {
        setPageNumber(pageNumber);
        setPageSize(pageSize);
        this.pageable = true;
    }

    public String generateId() {
        return new IdGeneratorFactory().generate();
    }

    public int getRows() {
        return rows;
    }

    public void setRows(int rows) {
        if (rows < 0) {
            throw new IllegalArgumentException("rows must not be negative: " + rows);
        }
        this.rows = rows;
        this.pageSize = rows;
        calculate();
    }

    public int getPageNumber() {
        return pageNumber;
    }

    public void setPageNumber(int pageNumber) {
        this.pageNumber = pageNumber <= 0 ? 1 : pageNumber;
        calculate();
    }

    public int getPageSize() {
        return pageSize;
    }

    public void setPageSize(int pageSize) {
        if (pageSize <= 0) {
            this.pageSize = DEFAULT_PAGE_SIZE;
        } else {
            this.pageSize = Math.min(pageSize, MAX_PAGE_SIZE);
        }
        calculate();
    }

    public String getSortOrder() {
        return sortOrder;
    }

    public void setSortOrder(String sortOrder) {
        this.sortOrder = sortOrder;
    }

    public String getSortKey() {
        return sortKey;
    }

    public void setSortKey(String sortKey) {
        this.sortKey = sortKey;
    }

    public String getOrderBy() {
        return orderBy;
    }

    public void setOrderBy(String orderBy) {
        this.orderBy = orderBy;
    }

    public boolean isPageable() {
        return pageable;
    }

    public void setPageable(boolean pageable) {
        this.pageable = pageable;
    }

    public void setPageable() {
        this.pageable = true;
    }

    public String getPageSelectId() {
        return pageSelectId;
    }

    public void setPageSelectId(String pageSelectId) {
        this.pageSelectId = pageSelectId;
    }

    public int getStartRow() {
        return startRow;
    }

    public void setStartRow(int startRow) {
        if (startRow < 0) {
            throw new IllegalArgumentException("startRow must not be negative: " + startRow);
        }
        this.startRow = startRow;
        calculate(startRow);
    }

    public int getEndRow() {
        return endRow;
    }

    public void setEndRow(int endRow) {
        if (endRow < 0) {
            throw new IllegalArgumentException("endRow must not be negative: " + endRow);
        }
        this.endRow = endRow;
    }

    public void calculate() {
        this.startRow = (this.pageNumber - 1) * this.pageSize;
        this.endRow = this.startRow + this.pageSize;
    }

    public void calculate(int startRow) {
        if (startRow == 0) {
            this.pageNumber = 1;
            return;
        }
        this.pageNumber = startRow / this.pageSize + (startRow % this.pageSize == 0 ? 0 : 1);
    }

    public void build() {
        this.pageSelectId = generateId();
        this.pageable = true;
        calculate();
    }

    public static JpaPage of(int page, int size) {
        return new JpaPage(page, size);
    }
}

package cn.tolim.brainid.communal.identity.scim.resources;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.*;

public class ScimSearchResult<T> {

    public static final String SCHEMA = "urn:ietf:params:scim:api:messages:2.0:ListResponse";
    public static final int MAX_RESULTS = 100;
    private long totalResults;
    private long itemsPerPage;
    private long startIndex;
    private Set<String> schemas = new HashSet<>(Collections.singletonList(SCHEMA));
    @JsonProperty("Resources")
    private List<T> resources = new ArrayList<>();

    ScimSearchResult() {
    }

    public ScimSearchResult(List<T> resources, long totalResults, long itemsPerPage, long startIndex) {
        this.resources = resources;
        this.totalResults = totalResults;
        this.itemsPerPage = itemsPerPage;
        this.startIndex = startIndex;
    }

    @JsonProperty("Resources")
    public List<T> getResources() {
        return resources;
    }

    public long getTotalResults() {
        return totalResults;
    }

    public Set<String> getSchemas() {
        return schemas;
    }

    public long getItemsPerPage() {
        return itemsPerPage;
    }

    public long getStartIndex() {
        return startIndex;
    }

    public static class Constants {
        public static final String FILTER = "filter";
        public static final String SORTBY = "sortBy";
        public static final String COUNT = "count";
        public static final String STARTINDEX = "startIndex";


    }
}

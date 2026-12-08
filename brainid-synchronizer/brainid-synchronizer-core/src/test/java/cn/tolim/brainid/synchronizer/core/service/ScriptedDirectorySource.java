package cn.tolim.brainid.synchronizer.core.service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import cn.tolim.brainid.synchronizer.core.model.DirectoryPage;
import cn.tolim.brainid.synchronizer.core.source.DirectorySource;

final class ScriptedDirectorySource implements DirectorySource {

    private final String provider;
    private final Map<String, DirectoryPage> pages = new HashMap<>();
    private final List<String> requestedCursors = new ArrayList<>();

    ScriptedDirectorySource(String provider) {
        this.provider = provider;
    }

    ScriptedDirectorySource page(String cursor, DirectoryPage page) {
        pages.put(cursor, page);
        return this;
    }

    @Override
    public String provider() {
        return provider;
    }

    @Override
    public DirectoryPage fetch(String cursor) {
        requestedCursors.add(cursor);
        DirectoryPage page = pages.get(cursor);
        if (page == null) {
            throw new AssertionError("unexpected directory cursor " + cursor);
        }
        return page;
    }

    List<String> requestedCursors() {
        return requestedCursors;
    }
}
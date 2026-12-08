package cn.tolim.brainid.synchronizer.core.source;

import cn.tolim.brainid.synchronizer.core.model.DirectoryPage;

public interface DirectorySource {

    String provider();

    // A null cursor requests the first page.
    DirectoryPage fetch(String cursor);
}
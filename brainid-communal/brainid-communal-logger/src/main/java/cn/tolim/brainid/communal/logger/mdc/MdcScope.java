package cn.tolim.brainid.communal.logger.mdc;

import java.util.Map;

public final class MdcScope implements AutoCloseable {

    private final Map<String, String> previous;

    MdcScope(Map<String, String> previous) {
        this.previous = previous;
    }

    @Override
    public void close() {
        MdcContexts.restore(previous);
    }
}
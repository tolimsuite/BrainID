package cn.tolim.brainid.communal.synchronizer.core.contract;

import cn.tolim.brainid.communal.data.synchronizer.entity.Synchronizers;

public interface ISynchronizerService {

    public void sync() throws Exception;

    public void setSynchronizer(Synchronizers synchronizer);

    // Providers without delta support ignore the mode and keep their full synchronization.
    default void setSyncMode(SyncMode syncMode) {
    }

    // The checkpoint value is the provider specific position a previous incremental run reached.
    default void setIncrementalCheckpoint(String lastValue) {
    }

    // Returning null keeps the stored checkpoint, because the provider cannot express a new position.
    default String checkpointAfterRun() {
        return null;
    }
}
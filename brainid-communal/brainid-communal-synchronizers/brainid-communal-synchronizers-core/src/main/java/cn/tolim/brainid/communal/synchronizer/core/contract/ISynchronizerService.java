package cn.tolim.brainid.communal.synchronizer.core.contract;

import cn.tolim.brainid.communal.data.synchronizer.entity.Synchronizers;

public interface ISynchronizerService {

    public void sync() throws Exception;

    public void setSynchronizer(Synchronizers synchronizer);
}

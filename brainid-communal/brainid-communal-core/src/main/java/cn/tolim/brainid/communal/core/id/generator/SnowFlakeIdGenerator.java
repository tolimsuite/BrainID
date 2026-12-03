package cn.tolim.brainid.communal.core.id.generator;

import cn.tolim.brainid.communal.core.id.SnowFlakeId;

public class SnowFlakeIdGenerator implements IdGenerator {

    SnowFlakeId snowFlakeId = new SnowFlakeId(0, 0);

    public SnowFlakeIdGenerator() {
        super();
    }

    public SnowFlakeIdGenerator(SnowFlakeId snowFlakeId) {
        super();
        this.snowFlakeId = snowFlakeId;
    }

    @Override
    public String generate() {
        return snowFlakeId.nextId() + "";
    }
}

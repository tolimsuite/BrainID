package cn.tolim.brainid.communal.data.config;

import cn.tolim.brainid.communal.core.id.SnowflakeIdGenerator;
import com.baomidou.mybatisplus.core.incrementer.IdentifierGenerator;

public final class SnowflakeIdentifierGenerator implements IdentifierGenerator {

    private final SnowflakeIdGenerator generator;

    public SnowflakeIdentifierGenerator(SnowflakeIdGenerator generator) {
        this.generator = generator;
    }

    @Override
    public Long nextId(Object entity) {
        return generator.nextId();
    }
}
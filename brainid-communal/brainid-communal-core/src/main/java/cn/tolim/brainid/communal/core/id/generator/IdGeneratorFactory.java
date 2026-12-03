package cn.tolim.brainid.communal.core.id.generator;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

public class IdGeneratorFactory {
    private static final Logger logger = LoggerFactory.getLogger(IdGeneratorFactory.class);

    static ConcurrentMap<String, IdGenerator> idGeneratorMap = new ConcurrentHashMap<>();

    static {
        register(GeneratorStrategy.UUID, new UuidStringGenerator());
        register(GeneratorStrategy.RANDOM, new RandomStringGenerator());
        register(GeneratorStrategy.SNOWFLAKE, new SnowFlakeIdGenerator());
    }

    String strategy = GeneratorStrategy.SNOWFLAKE;

    public IdGeneratorFactory() {
        super();
    }

    public IdGeneratorFactory(String strategy) {
        super();
        this.strategy = strategy.toLowerCase();
    }

    public static void register(String strategy, IdGenerator generator) {
        strategy = strategy.toLowerCase();
        idGeneratorMap.put(strategy, generator);
        logger.debug("Register IdGenerator strategy {} -> {}", strategy, generator.getClass().getName());
    }

    public String generate() {
        return this.generate(strategy);
    }

    public String generate(String strategy) {
        if (idGeneratorMap.containsKey(strategy.toLowerCase())) {
            return idGeneratorMap.get(strategy.toLowerCase()).generate();
        }
        return idGeneratorMap.get(GeneratorStrategy.RANDOM).generate();
    }

    public static class GeneratorStrategy {
        public static final String UUID = "uuid";
        public static final String RANDOM = "random";
        public static final String SNOWFLAKE = "snowflake";
    }
}

package cn.tolim.brainid.communal.core.id.generator;

import cn.tolim.brainid.communal.core.util.text.StringGenerator;

public class UuidStringGenerator implements IdGenerator {

    StringGenerator stringGenerator = new StringGenerator();

    public UuidStringGenerator() {
        super();
    }

    @Override
    public String generate() {
        return stringGenerator.uuidGenerate();

    }

}

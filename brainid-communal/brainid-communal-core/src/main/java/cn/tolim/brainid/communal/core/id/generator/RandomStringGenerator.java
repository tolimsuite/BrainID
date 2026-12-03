package cn.tolim.brainid.communal.core.id.generator;

import cn.tolim.brainid.communal.core.util.text.StringGenerator;

public class RandomStringGenerator implements IdGenerator {

    StringGenerator stringGenerator = new StringGenerator();

    public RandomStringGenerator() {
        super();
    }

    @Override
    public String generate() {
        return stringGenerator.randomGenerate();
    }

}

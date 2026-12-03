package cn.tolim.brainid.communal.authentication.captcha.text;

import com.google.code.kaptcha.text.TextProducer;
import com.google.code.kaptcha.util.Configurable;

import java.util.Random;

public class UniqueTextCreator extends Configurable implements TextProducer {
    Random rand = new Random();

    @Override
    public String getText() {
        int length = getConfig().getTextProducerCharLength();
        char[] chars = getConfig().getTextProducerCharString();
        StringBuffer text = new StringBuffer();
        int i = 0;
        while (i < length) {
            char word = chars[rand.nextInt(chars.length)];
            if (text.indexOf(word + "") <= -1) {
                text.append(word);
                i++;
            }
        }
        return text.toString();
    }

}

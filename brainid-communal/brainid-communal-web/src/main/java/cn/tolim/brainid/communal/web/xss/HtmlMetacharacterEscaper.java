package cn.tolim.brainid.communal.web.xss;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class HtmlMetacharacterEscaper {

    private static final Pattern EXISTING_ENTITY = Pattern.compile(
            "&(?:#[0-9]{1,7}|#[xX][0-9a-fA-F]{1,6}|[a-zA-Z][a-zA-Z0-9]{1,31});");

    private HtmlMetacharacterEscaper() {
    }

    // entity-shaped sequences are kept so filtering an already escaped value cannot double-escape it
    static String escape(String value) {
        Matcher entity = EXISTING_ENTITY.matcher(value);
        StringBuilder escaped = new StringBuilder(value.length());
        for (int index = 0; index < value.length(); index++) {
            char character = value.charAt(index);
            switch (character) {
                case '&' -> escaped.append(isEntityStart(entity, index, value.length()) ? "&" : "&amp;");
                case '<' -> escaped.append("&lt;");
                case '>' -> escaped.append("&gt;");
                case '"' -> escaped.append("&quot;");
                case '\'' -> escaped.append("&#39;");
                default -> escaped.append(character);
            }
        }
        return escaped.toString();
    }

    private static boolean isEntityStart(Matcher entity, int index, int length) {
        entity.region(index, length);
        return entity.lookingAt();
    }
}
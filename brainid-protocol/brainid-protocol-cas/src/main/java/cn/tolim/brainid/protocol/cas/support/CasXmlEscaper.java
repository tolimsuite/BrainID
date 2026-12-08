package cn.tolim.brainid.protocol.cas.support;

public final class CasXmlEscaper {

    public static String escape(String value) {
        StringBuilder escaped = new StringBuilder(value.length() + 16);
        for (int index = 0; index < value.length(); index++) {
            char character = value.charAt(index);
            switch (character) {
                case '&' -> escaped.append("&amp;");
                case '<' -> escaped.append("&lt;");
                case '>' -> escaped.append("&gt;");
                case '"' -> escaped.append("&quot;");
                case '\'' -> escaped.append("&apos;");
                default -> appendIfValidXmlCharacter(escaped, character);
            }
        }
        return escaped.toString();
    }

    // XML 1.0 forbids most C0 control characters, so they are dropped instead of corrupting the document.
    private static void appendIfValidXmlCharacter(StringBuilder escaped, char character) {
        if (character >= 0x20 || character == '\n' || character == '\r' || character == '\t') {
            escaped.append(character);
        }
    }

    private CasXmlEscaper() {
    }
}
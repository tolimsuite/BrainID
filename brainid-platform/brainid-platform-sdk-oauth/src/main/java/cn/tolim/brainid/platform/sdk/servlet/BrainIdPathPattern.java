package cn.tolim.brainid.platform.sdk.servlet;

final class BrainIdPathPattern {

    private BrainIdPathPattern() {
    }

    static boolean matches(String pattern, String path) {
        if (pattern.equals(path)) {
            return true;
        }
        return path.matches(toRegex(pattern));
    }

    private static String toRegex(String pattern) {
        StringBuilder regex = new StringBuilder("^");
        for (int index = 0; index < pattern.length(); index++) {
            char character = pattern.charAt(index);
            if (character == '*') {
                boolean recursive = index + 1 < pattern.length()
                        && pattern.charAt(index + 1) == '*';
                if (recursive) {
                    regex.append(".*");
                    index++;
                } else {
                    regex.append("[^/]*");
                }
            } else if ("\\.[]{}()+-^$|?".indexOf(character) >= 0) {
                regex.append('\\').append(character);
            } else {
                regex.append(character);
            }
        }
        return regex.append('$').toString();
    }
}

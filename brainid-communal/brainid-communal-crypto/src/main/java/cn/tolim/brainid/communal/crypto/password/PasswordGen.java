package cn.tolim.brainid.communal.crypto.password;

import cn.tolim.brainid.communal.crypto.CryptoFacade;

public class PasswordGen {

    public static String CHAR_LOWERCASE = "abcdefghijklmnopqrstuvwxyz";
    public static String CHAR_UPPERCASE = "ABCDEFGHIJKLMNOPQRSTUVWXYZ";
    public static String CHAR_NUMBERS = "0123456789";
    public static String CHAR_SPECIAL = "~@#^()[]*$-+?_&=!%{}/";
    public static String CHAR_DEFAULT = CHAR_LOWERCASE + CHAR_NUMBERS + CHAR_UPPERCASE;
    public static int DEFAULT_LENGTH = 8;
    private int length;

    public PasswordGen() {
        length = DEFAULT_LENGTH;
    }

    public PasswordGen(int length) {
        this.length = length;
    }

    public String gen() {
        this.length = DEFAULT_LENGTH;
        return gen(length);
    }

    public String gen(int length) {
        this.length = length;
        return gen(CHAR_DEFAULT, length);
    }

    public String gen(int lowerCase, int upperCase, int numbers, int special) {
        StringBuffer password = new StringBuffer("");
        password.append(gen(CHAR_LOWERCASE, lowerCase));
        password.append(gen(CHAR_NUMBERS, numbers));
        password.append(gen(CHAR_UPPERCASE, upperCase));
        password.append(gen(CHAR_SPECIAL, special));
        password.append(gen(CHAR_DEFAULT, length - lowerCase - upperCase - numbers - special));

        return shuffle(password.toString());
    }

    public String gen(final String charString, int length) {
        if (charString == null || charString.isEmpty()) {
            throw new IllegalArgumentException("Character set must not be empty");
        }
        if (length < 1) {
            return "";
        }
        long distinct = charString.chars().distinct().count();
        if (length > distinct) {
            throw new IllegalArgumentException(
                    "Requested password length " + length + " exceeds the "
                            + distinct + " distinct characters available");
        }
        int i = 0;
        StringBuffer password = new StringBuffer("");
        while (i < length) {
            int randomPosition = CryptoFacade.randomInt(charString.length());
            if (password.indexOf(charString.charAt(randomPosition) + "") < 0) {
                password.append(charString.charAt(randomPosition));
                i++;
            }
        }
        return password.toString();
    }

    public String shuffle(final String charString) {
        if (charString == null) {
            throw new IllegalArgumentException("Text to shuffle must not be null");
        }
        char[] characters = charString.toCharArray();
        for (int i = characters.length - 1; i > 0; i--) {
            int position = CryptoFacade.randomInt(i + 1);
            char current = characters[i];
            characters[i] = characters[position];
            characters[position] = current;
        }
        return new String(characters);
    }

}

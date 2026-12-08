package cn.tolim.brainid.communal.sensitive.mask;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.jupiter.api.Test;

class MaskingTest {

    private static final String GRINNING_FACE = "\uD83D\uDE00";

    @Test
    void returnsNullValueAsNullForEveryType() {
        for (MaskType type : MaskType.values()) {
            assertThat(Masking.mask(type, null)).isNull();
        }
    }

    @Test
    void returnsBlankValuesUnchanged() {
        for (MaskType type : MaskType.values()) {
            assertThat(Masking.mask(type, "")).isEmpty();
            assertThat(Masking.mask(type, "   ")).isEqualTo("   ");
            assertThat(Masking.mask(type, "\t\n")).isEqualTo("\t\n");
        }
    }

    @Test
    void rejectsNullType() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> Masking.mask(null, "alice@example.com"))
                .withMessage("mask type must not be null");
    }

    @Test
    void masksEmailKeepingFirstLocalCharacterAndDomain() {
        assertThat(Masking.email("alice@example.com")).isEqualTo("a***@example.com");
        assertThat(Masking.email("ALICE@Example.COM")).isEqualTo("A***@Example.COM");
        assertThat(Masking.email("张三@例子.中国")).isEqualTo("张***@例子.中国");
    }

    @Test
    void masksSingleCharacterEmailLocalPartCompletely() {
        assertThat(Masking.email("a@example.com")).isEqualTo("***@example.com");
    }

    @Test
    void masksEmptyEmailLocalPartWithoutRevealingIt() {
        assertThat(Masking.email("@example.com")).isEqualTo("***@example.com");
    }

    @Test
    void masksEmailWithoutAtSignKeepingFirstCharacter() {
        assertThat(Masking.email("alice")).isEqualTo("a***");
        assertThat(Masking.email("ab")).isEqualTo("a***");
        assertThat(Masking.email("a")).isEqualTo("***");
    }

    @Test
    void splitsEmailAtTheLastAtSign() {
        assertThat(Masking.email("first.last@sub@example.com")).isEqualTo("f***@example.com");
    }

    @Test
    void emailMaskingNeverKeepsTheLocalPart() {
        String masked = Masking.email("alice.smith@example.com");

        assertThat(masked).isEqualTo("a***@example.com");
        assertThat(masked).doesNotContain("alice").doesNotContain("lice").doesNotContain("smith");
    }

    @Test
    void masksPhoneKeepingFirstThreeAndLastFourCharacters() {
        assertThat(Masking.phone("13800138000")).isEqualTo("138****8000");
    }

    @Test
    void masksE164PhoneKeepingCountryCodePrefixAndSuffix() {
        assertThat(Masking.phone("+8613800138000")).isEqualTo("+86*******8000");
        assertThat(Masking.phone("+4915112345678")).isEqualTo("+49*******5678");
    }

    @Test
    void masksAllCharactersOfShortPhones() {
        assertThat(Masking.phone("1")).isEqualTo("*");
        assertThat(Masking.phone("1234")).isEqualTo("****");
        assertThat(Masking.phone("12345")).isEqualTo("*****");
        assertThat(Masking.phone("1234567")).isEqualTo("*******");
    }

    @Test
    void masksShortestPhoneThatCanKeepPrefixAndSuffix() {
        assertThat(Masking.phone("12345678")).isEqualTo("123*5678");
    }

    @Test
    void phoneMaskingKeepsLengthAndNeverKeepsTheMiddleCharacters() {
        String value = "13800138000";
        String masked = Masking.phone(value);

        assertThat(masked).isEqualTo("138****8000");
        assertThat(masked).hasSameSizeAs(value);
        assertThat(masked).doesNotContain("001").doesNotContain("0013").doesNotContain("38001");
    }

    @Test
    void masksNameKeepingFirstCodePoint() {
        assertThat(Masking.name("张三丰")).isEqualTo("张**");
        assertThat(Masking.name("Alice")).isEqualTo("A****");
    }

    @Test
    void nameMaskingNeverKeepsTheRemainingCharacters() {
        String masked = Masking.name("张三丰");

        assertThat(masked).isEqualTo("张**");
        assertThat(masked).doesNotContain("三").doesNotContain("丰");
    }

    @Test
    void masksSingleCharacterNameCompletely() {
        assertThat(Masking.name("李")).isEqualTo("*");
    }

    @Test
    void treatsSurrogatePairNameAsOneCodePoint() {
        assertThat(Masking.name(GRINNING_FACE)).isEqualTo("*");
        assertThat(Masking.name(GRINNING_FACE + GRINNING_FACE)).isEqualTo(GRINNING_FACE + "*");
    }

    @Test
    void keepsSurrogatePairIntactInMaskedName() {
        String masked = Masking.name("王" + GRINNING_FACE + "小明");

        assertThat(masked).isEqualTo("王***");
        assertThat(masked.codePointCount(0, masked.length())).isEqualTo(4);
        assertThat(masked).doesNotContain(GRINNING_FACE);
    }

    @Test
    void masksIdCardKeepingFirstSixAndLastFourCharacters() {
        assertThat(Masking.idCard("110101199003071234")).isEqualTo("110101********1234");
    }

    @Test
    void masksFifteenCharacterIdCardKeepingFirstSixAndLastFour() {
        assertThat(Masking.idCard("110101900307123")).isEqualTo("110101*****7123");
    }

    @Test
    void masksIdCardOfTenCharactersKeepingOnlyLastFour() {
        assertThat(Masking.idCard("1234567890")).isEqualTo("******7890");
    }

    @Test
    void masksIdCardBetweenFiveAndTenCharactersKeepingLastFour() {
        assertThat(Masking.idCard("12345")).isEqualTo("*2345");
        assertThat(Masking.idCard("12345678")).isEqualTo("****5678");
    }

    @Test
    void masksAllCharactersOfIdCardShorterThanFive() {
        assertThat(Masking.idCard("1")).isEqualTo("*");
        assertThat(Masking.idCard("1234")).isEqualTo("****");
    }

    @Test
    void idCardMaskingNeverKeepsTheMiddleCharacters() {
        String masked = Masking.idCard("110101199003071234");

        assertThat(masked).isEqualTo("110101********1234");
        assertThat(masked).doesNotContain("19900307").doesNotContain("990307");
        assertThat(masked).hasSameSizeAs("110101199003071234");
    }

    @Test
    void countsCodePointsWhenMaskingIdCardWithSurrogatePair() {
        String value = "ABCDEF" + GRINNING_FACE + "1234";
        String masked = Masking.idCard(value);

        assertThat(masked).isEqualTo("ABCDEF*1234");
        assertThat(masked.codePointCount(0, masked.length()))
                .isEqualTo(value.codePointCount(0, value.length()))
                .isEqualTo(11);
        assertThat(masked).doesNotContain(GRINNING_FACE);
    }

    @Test
    void convenienceMethodsMatchTheExplicitType() {
        assertThat(Masking.email("alice@example.com")).isEqualTo(Masking.mask(MaskType.EMAIL, "alice@example.com"));
        assertThat(Masking.phone("13800138000")).isEqualTo(Masking.mask(MaskType.PHONE, "13800138000"));
        assertThat(Masking.name("张三丰")).isEqualTo(Masking.mask(MaskType.NAME, "张三丰"));
        assertThat(Masking.idCard("110101199003071234")).isEqualTo(Masking.mask(MaskType.ID_CARD, "110101199003071234"));
    }
}
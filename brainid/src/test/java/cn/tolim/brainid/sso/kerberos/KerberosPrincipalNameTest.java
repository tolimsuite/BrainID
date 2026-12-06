package cn.tolim.brainid.sso.kerberos;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class KerberosPrincipalNameTest {

    @Test
    void stripsTheRealmAndLowercasesTheAccount() {
        KerberosPrincipalName name = KerberosPrincipalName.parse("Alice@Example.Test");

        assertThat(name.account()).isEqualTo("alice");
        assertThat(name.realm()).isEqualTo("EXAMPLE.TEST");
    }

    @Test
    void normalizesAPrincipalWithoutARealm() {
        KerberosPrincipalName name = KerberosPrincipalName.parse("ALICE");

        assertThat(name.account()).isEqualTo("alice");
        assertThat(name.realm()).isEmpty();
    }

    @Test
    void rejectsAPrincipalWithoutAnAccount() {
        assertThatThrownBy(() -> KerberosPrincipalName.parse(" @EXAMPLE.TEST"))
                .isInstanceOf(KerberosTicketException.class)
                .hasMessageContaining("account name");
    }
}
package cn.tolim.brainid.sso.kerberos;

import java.util.Locale;

public record KerberosPrincipalName(String account, String realm) {

    // BrainID accounts are case-insensitive, so the account is folded before the directory lookup.
    public static KerberosPrincipalName parse(String gssName) {
        String candidate = gssName == null ? "" : gssName.trim();
        int separator = candidate.lastIndexOf('@');
        String account = separator < 0 ? candidate : candidate.substring(0, separator);
        String realm = separator < 0 ? "" : candidate.substring(separator + 1);
        if (account.isEmpty()) {
            throw new KerberosTicketException("The Kerberos ticket carries no account name");
        }
        return new KerberosPrincipalName(
                account.toLowerCase(Locale.ROOT), realm.toUpperCase(Locale.ROOT));
    }
}
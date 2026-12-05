package cn.tolim.brainid.communal.synchronizer.core.ldap;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.naming.NamingEnumeration;
import javax.naming.NamingException;
import javax.naming.directory.DirContext;
import javax.naming.directory.SearchControls;
import javax.naming.directory.SearchResult;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.regex.Pattern;

public final class DeltaCheckpoint {

    private static final Logger _logger = LoggerFactory.getLogger(DeltaCheckpoint.class);

    private static final DateTimeFormatter GENERALIZED_TIME =
            DateTimeFormatter.ofPattern("yyyyMMddHHmmss'Z'", Locale.ROOT).withZone(ZoneOffset.UTC);
    private static final Pattern GENERALIZED_TIME_PATTERN = Pattern.compile("\\d{14}Z");

    private DeltaCheckpoint() {
    }

    public static String of(Instant instant) {
        return GENERALIZED_TIME.format(instant);
    }

    public static boolean isGeneralizedTime(String value) {
        return value != null && GENERALIZED_TIME_PATTERN.matcher(value).matches();
    }

    public static boolean supports(DirContext context, String baseDn, String attribute) {
        if (context == null) {
            return false;
        }
        SearchControls controls = new SearchControls();
        controls.setSearchScope(SearchControls.SUBTREE_SCOPE);
        controls.setCountLimit(1);
        controls.setReturningAttributes(new String[]{attribute});
        NamingEnumeration<SearchResult> entries = null;
        try {
            entries = context.search(baseDn, "(" + attribute + "=*)", controls);
            return entries.hasMore();
        } catch (NamingException exception) {
            // a directory without the operational attribute can only be synchronized in full
            _logger.info("Directory does not expose a usable {} attribute, falling back to a full run",
                    attribute, exception);
            return false;
        } finally {
            close(entries);
        }
    }

    private static void close(NamingEnumeration<?> entries) {
        if (entries == null) {
            return;
        }
        try {
            entries.close();
        } catch (NamingException ignored) {
            // the probe result is already determined, a failed close cannot change it
        }
    }
}
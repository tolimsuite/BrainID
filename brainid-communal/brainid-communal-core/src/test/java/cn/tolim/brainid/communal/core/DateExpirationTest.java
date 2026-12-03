package cn.tolim.brainid.communal.core;

import cn.tolim.brainid.communal.core.util.date.DateUtils;
import org.joda.time.DateTime;

import java.util.Date;

public class DateExpirationTest {

    public static void main(String[] args) {
        Date now = DateTime.now().toDate();
        Date uDate = DateUtils.parse("2025-01-04 16:59:53", DateUtils.FORMAT_DATE_YYYY_MM_DD_HH_MM_SS);

        System.out.println("user time " + DateUtils.formatDateTime(uDate));
        System.out.println("now  time " + DateUtils.formatDateTime(now));

        System.out.println("after " + uDate.after(now));
        System.out.println("before " + uDate.before(now));
    }

}

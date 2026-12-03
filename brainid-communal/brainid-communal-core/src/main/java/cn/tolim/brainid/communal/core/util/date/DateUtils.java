package cn.tolim.brainid.communal.core.util.date;

import org.joda.time.DateTime;
import org.joda.time.chrono.ISOChronology;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Timestamp;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;


public class DateUtils {
    private static final Logger _logger = LoggerFactory.getLogger(DateUtils.class);

    public static final String FORMAT_DATE_DEFAULT = "yyyy-MM-dd";

    public static final String FORMAT_DATE_YYYYMMDD = "yyyyMMdd";

    public static final String FORMAT_DATE_YYYY_MM_DD = "yyyy-MM-dd";

    public static final String FORMAT_DATE_PATTERN_1 = "yyyy/MM/dd";
    public static final String FORMAT_DATE_PATTERN_2 = "yyyy/M/dd";
    public static final String FORMAT_DATE_PATTERN_3 = "yyyy/MM/d";
    public static final String FORMAT_DATE_PATTERN_4 = "yyyy/M/d";
    public static final String FORMAT_DATE_YYYYMMDDHHMMSS = "yyyyMMddHHmmss";

    public static final String FORMAT_DATE_ISO_TIMESTAMP = "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'";

    public static final String FORMAT_DATE_YYYY_MM_DD_HH_MM_SS = "yyyy-MM-dd HH:mm:ss";

    public static final String FORMAT_DATE_YYYY_MM_DD_HHMM = "yyyy-MM-dd HHmm";

    public static final String FORMAT_DATE_YYYY_MM_DD_HH_MM = "yyyy-MM-dd HH:mm";

    public static final String FORMAT_DATE_HH_MM = "HH:mm";

    public static final String FORMAT_DATE_HH_MM_SS = "HH:mm:ss";

    public static final String FORMAT_DATE_HHMM = "HHmm";

    public static final String FORMAT_DATE_HHMMSS = "HHmmss";

    public static final String FORMAT_WORK_TIME = "yyyy-MM-dd HHmmss";
    private static long MILLISECOND_ONE_MINUTE = 60 * 1000;
    private static long MILLISECOND_ONE_HOUR = 3600 * 1000;
    private static long MILLISECOND_ONE_DAY = MILLISECOND_ONE_HOUR * 24;

    public static final int compareDate(String stringValue1, String stringValue2)
            throws ParseException {
        Date date1 = tryParse(stringValue1);
        if (date1 == null) {
            throw new ParseException("Can not parse " + stringValue1 + " to Date.", 0);
        }
        Date date2 = tryParse(stringValue2);
        if (date2 == null) {
            throw new ParseException("Can not parse " + stringValue1 + " to Date.", 0);
        }
        return date1.compareTo(date2);
    }

    public static final String getCurrentDateAsString() {
        return getCurrentDateAsString(FORMAT_DATE_DEFAULT);
    }

    public static final String getCurrentDateTimeAsString() {
        return getCurrentDateAsString(FORMAT_DATE_YYYY_MM_DD_HH_MM_SS);
    }

    public static final String getCurrentDateAsString(String formatPattern) {
        Date date = new Date();
        return format(date, formatPattern);
    }

    public static final String getFormtPattern1ToPattern2(String stringValue, String formatPattern1, String formatPattern2) {
        Date date = parse(stringValue, formatPattern1);
        return format(date, formatPattern2);
    }

    public static final Date getCurrentDate() {
        return new Date();
    }

    public static final String getTodayOfWeek() {
        Calendar calendar = Calendar.getInstance();
        Date date = new Date();
        calendar.setTime(date);
        int dayOfWeek = calendar.get(Calendar.DAY_OF_WEEK) - 1;
        return dayOfWeek + "";
    }

    public static final boolean compareTime(String startTime, String endTime) throws ParseException {
        SimpleDateFormat sdf = new SimpleDateFormat("hh:mm:ss");
        Date start = sdf.parse(startTime);
        Date end = sdf.parse(endTime);
        if (start.before(end)) {
            return true;
        }
        return false;
    }

    public static boolean compareTime(String endDate, Date startDate, String datePattern) {
        Date valueDate = DateUtils.parse(endDate, datePattern);
        return valueDate.before(startDate);
    }

    public static final String format(Date date) {
        if (date == null) {
            return "";
        }
        return format(date, FORMAT_DATE_DEFAULT);
    }

    public static final String formatDateTime(Date date) {
        if (date == null) {
            return "";
        }
        return format(date, FORMAT_DATE_YYYY_MM_DD_HH_MM_SS);
    }

    public static final String formatTimestamp(Date date) {
        if (date == null) {
            return "";
        }
        return format(date, "yyyy-MM-dd HH:mm:ss.SSS");
    }

    public static final Date parseTimestamp(String date) {
        if (date == null) {
            return null;
        }
        return parse(date, "yyyy-MM-dd HH:mm:ss.SSS");
    }

    public static final String format(Date date, String formatPattern) {
        if (date == null) {
            return "";
        }
        return new SimpleDateFormat(formatPattern).format(date);
    }

    public static final Date parse(String stringValue) {
        return parse(stringValue, FORMAT_DATE_DEFAULT);
    }

    public static final Date parse(String stringValue, String formatPattern) {
        SimpleDateFormat format = new SimpleDateFormat(formatPattern);
        try {
            return format.parse(stringValue);
        } catch (ParseException e) {
            _logger.error("Failed to parse date '{}' with pattern '{}'", stringValue, formatPattern, e);
            throw new IllegalArgumentException(
                    "Failed to parse date '" + stringValue + "' with pattern '" + formatPattern + "'", e);
        }
    }

    public static final Date tryParse(String stringValue) {
        Date date = parseOrNull(stringValue, FORMAT_DATE_YYYY_MM_DD);
        if (date != null) {
            return date;
        }
        date = parseOrNull(stringValue, FORMAT_DATE_YYYYMMDD);
        if (date != null) {
            return date;
        }
        date = parseOrNull(stringValue, FORMAT_DATE_YYYYMMDDHHMMSS);
        if (date != null) {
            return date;
        }
        date = parseOrNull(stringValue, FORMAT_DATE_YYYY_MM_DD_HH_MM_SS);
        if (date != null) {
            return date;
        }
        date = parseOrNull(stringValue, FORMAT_DATE_YYYY_MM_DD_HHMM);
        if (date != null) {
            return date;
        }
        date = parseOrNull(stringValue, FORMAT_DATE_PATTERN_1);
        if (date != null) {
            return date;
        }
        date = parseOrNull(stringValue, FORMAT_DATE_PATTERN_2);
        if (date != null) {
            return date;
        }
        date = parseOrNull(stringValue, FORMAT_DATE_PATTERN_3);
        if (date != null) {
            return date;
        }
        date = parseOrNull(stringValue, FORMAT_DATE_PATTERN_4);
        if (date != null) {
            return date;
        }
        return date;
    }

    private static Date parseOrNull(String stringValue, String formatPattern) {
        try {
            return new SimpleDateFormat(formatPattern).parse(stringValue);
        } catch (ParseException e) {
            return null;
        }
    }

    public static int getDayOfWeek(int SUN_FST_DAY_OF_WEEK) {
        if (SUN_FST_DAY_OF_WEEK > 7 || SUN_FST_DAY_OF_WEEK < 1) {
            return 0;
        }
        if (SUN_FST_DAY_OF_WEEK == 1) {
            return 7;
        }
        return SUN_FST_DAY_OF_WEEK - 1;
    }

    public static Timestamp parseTimestamp(String stringValue,
                                           String formatPattern) {
        return new Timestamp(parse(stringValue, formatPattern).getTime());
    }

    public static Timestamp parseTimestamp(Date d) {
        return new Timestamp(d.getTime());
    }

    public static Date addMilliseconds(Date date, int amount) {
        return add(date, Calendar.MILLISECOND, amount);
    }

    public static Date addMinutes(Date date, int amount) {
        return add(date, Calendar.MINUTE, amount);
    }

    public static Date add(Date date, int calendarField, int amount) {
        if (date == null) {
            throw new IllegalArgumentException("The date must not be null");
        }
        Calendar c = Calendar.getInstance();
        c.setTime(date);
        c.add(calendarField, amount);
        return c.getTime();
    }

    public static String getExchangeFormat(String dateStr, String sourFormat, String destFormat) {
        SimpleDateFormat sdf = new SimpleDateFormat(destFormat);
        return sdf.format(parse(dateStr, sourFormat));
    }

    public static Date plugOneDate(Date date) {
        return new Date(date.getTime() + 24 * 60 * 60 * 1000L);
    }

    public static Date getNextDay(Date date) {
        Date nextDay = new Date(date.getTime() + 24 * 60 * 60 * 1000L);
        Calendar cal = Calendar.getInstance();
        cal.setTime(nextDay);
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        nextDay = cal.getTime();
        return nextDay;
    }

    public static Date truncateTime(Date date) {
        if (date == null) {
            return null;
        }

        Calendar c = Calendar.getInstance();
        c.setTime(date);
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);

        return c.getTime();
    }

    public static Date addDate(Date date, int year, int month, int day, int hour, int minute, int second, int milliSecond) {
        if (date == null) {
            return null;
        }

        Calendar c = Calendar.getInstance();
        c.setTime(date);
        c.add(Calendar.YEAR, year);
        c.add(Calendar.MONTH, month);
        c.add(Calendar.DATE, day);
        c.add(Calendar.HOUR_OF_DAY, hour);
        c.add(Calendar.MINUTE, minute);
        c.add(Calendar.SECOND, second);
        c.add(Calendar.MILLISECOND, milliSecond);

        return c.getTime();
    }

    public static Date addDate(Date date, int year, int month, int day, int hour, int minute, int second) {
        return addDate(date, year, month, day, hour, minute, second, 0);
    }

    public static Date addDate(Date date, int hour, int minute, int second) {
        return addDate(date, 0, 0, 0, hour, minute, second, 0);
    }

    public static int getIntervalDays(Date day1, Date day2) {
        if (day1 == null || day2 == null) {
            throw new IllegalArgumentException("Argument day1 or day2 must be not null.");
        }

        Date day1ToUse = truncateTime(day1);
        Date day2ToUse = truncateTime(day2);
        long intervalMilliSecond = getIntervalMilliSeconds(day1ToUse, day2ToUse);

        return (int) (intervalMilliSecond / (24 * 60 * 60 * 1000));
    }

    public static int getIntervalMonths(Date day1, Date day2) {
        if (day1 == null || day2 == null) {
            throw new IllegalArgumentException("Argument day1 or day2 must be not null.");
        }

        Calendar calDay1 = Calendar.getInstance();
        calDay1.setTime(day1);
        Calendar calDay2 = Calendar.getInstance();
        calDay2.setTime(day2);

        int yearInterval = calDay1.get(Calendar.YEAR) - calDay2.get(Calendar.YEAR);
        int monthInterval = calDay1.get(Calendar.MONTH) - calDay2.get(Calendar.MONTH);

        return yearInterval * 12 + monthInterval;
    }

    public static int getIntervalYears(Date day1, Date day2) {
        if (day1 == null || day2 == null) {
            throw new IllegalArgumentException("Argument day1 or day2 must be not null.");
        }

        Calendar calDay1 = Calendar.getInstance();
        calDay1.setTime(day1);
        Calendar calDay2 = Calendar.getInstance();
        calDay2.setTime(day2);

        return calDay1.get(Calendar.YEAR) - calDay2.get(Calendar.YEAR);
    }

    public static String intervalFormatDisplay(Date start, Date end) {
        long minus = getIntervalMilliSeconds(end, start);
        if (minus < 0) {
            throw new IllegalArgumentException("The date end must great than or equal the date start.");
        }

        StringBuilder interval = new StringBuilder();
        long days = minus / MILLISECOND_ONE_DAY;
        if (days > 0) {
            interval.append(days).append("��");
        }

        minus -= days * MILLISECOND_ONE_DAY;
        long hours = minus / MILLISECOND_ONE_HOUR;
        if (hours > 0) {
            interval.append(hours).append("Сʱ");
        }

        minus -= hours * MILLISECOND_ONE_HOUR;
        long minutes = minus / MILLISECOND_ONE_MINUTE;
        if (minutes > 0) {
            interval.append(minutes).append("��");
        }

        minus -= minutes * MILLISECOND_ONE_MINUTE;
        long seconds = minus / 1000;
        if (seconds > 0) {
            interval.append(seconds).append("��");
        }

        long millis = minus - seconds * 1000;
        if (millis > 0) {
            interval.append(millis).append("����");
        }

        return interval.toString();
    }

    public static long getIntervalMilliSeconds(Date day1, Date day2) {
        if (day1 == null || day2 == null) {
            throw new IllegalArgumentException("Argument day1 or day2 must be not null.");
        }

        return day1.getTime() - day2.getTime();
    }

    public static String toUtc(java.util.Date date) {
        DateTime datetime = new DateTime(date, ISOChronology.getInstanceUTC());
        return datetime.toString();
    }

    public static String toUtc(DateTime dateTime) {
        return dateTime.toString();
    }

    public static String toUtc(String date) {
        DateTime datetime = new DateTime(date, ISOChronology.getInstanceUTC());
        return datetime.toString();
    }

    public static DateTime toUtcDate(String date) {
        DateTime datetime = new DateTime(date, ISOChronology.getInstanceUTC());
        return datetime;
    }

    public static String toUtcLocal(java.util.Date date) {
        DateTime datetime = new DateTime(date, ISOChronology.getInstance());
        return datetime.toString();
    }

    public static String toUtcLocal(String date) {
        DateTime datetime = new DateTime(date, ISOChronology.getInstance());
        return datetime.toString();
    }

}

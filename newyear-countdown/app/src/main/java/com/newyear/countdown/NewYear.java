package com.newyear.countdown;

import java.util.Calendar;
import java.util.GregorianCalendar;

/** Calendar maths, in the phone's own time zone, so it works for every year. */
final class NewYear {
    private NewYear() {}

    /** The first 1 January 00:00 strictly after {@code now}. */
    static long next(long now) {
        Calendar c = new GregorianCalendar();
        c.setTimeInMillis(now);
        int y = c.get(Calendar.YEAR) + 1;
        c.clear();
        c.set(y, Calendar.JANUARY, 1, 0, 0, 0);
        return c.getTimeInMillis();
    }

    static int year(long time) {
        Calendar c = new GregorianCalendar();
        c.setTimeInMillis(time);
        return c.get(Calendar.YEAR);
    }

    static boolean isNewYearsDay(long time) {
        Calendar c = new GregorianCalendar();
        c.setTimeInMillis(time);
        return c.get(Calendar.DAY_OF_YEAR) == 1;
    }

    /** How much of the current year has gone, 0..1. */
    static double progress(long now) {
        long end = next(now);
        Calendar c = new GregorianCalendar();
        c.setTimeInMillis(now);
        int y = c.get(Calendar.YEAR);
        c.clear();
        c.set(y, Calendar.JANUARY, 1, 0, 0, 0);
        long start = c.getTimeInMillis();
        return (now - start) / (double) (end - start);
    }
}

package com.zad.almoslem;

import java.util.Calendar;
import java.util.TimeZone;

/**
 * Prayer times computed on the phone, with no network.
 *
 * Standard solar calculation: the sun's declination and the equation of time give solar
 * noon, and the twilight angles give Fajr and Isha. Method differences are the two
 * angles, the Asr shadow factor, and an optional fixed interval for Isha (Umm al-Qura).
 */
public final class PrayerTimesCalculator {

    public static final int METHOD_EGYPT = 5;
    public static final int METHOD_UMM_AL_QURA = 4;
    public static final int METHOD_MWL = 3;
    public static final int METHOD_ISNA = 2;
    public static final int METHOD_KARACHI = 1;

    /** Result in minutes after local midnight; -1 means the time does not occur that day. */
    public static final class Times {
        public final int fajr, sunrise, dhuhr, asr, maghrib, isha;
        Times(int fajr, int sunrise, int dhuhr, int asr, int maghrib, int isha) {
            this.fajr = fajr; this.sunrise = sunrise; this.dhuhr = dhuhr;
            this.asr = asr; this.maghrib = maghrib; this.isha = isha;
        }
    }

    private PrayerTimesCalculator() {}

    public static Times compute(Calendar day, double latitude, double longitude, TimeZone zone, int method, boolean hanafiAsr) {
        Calendar local = (Calendar) day.clone();
        local.setTimeZone(zone);
        int year = local.get(Calendar.YEAR);
        int month = local.get(Calendar.MONTH) + 1;
        int date = local.get(Calendar.DAY_OF_MONTH);
        double tz = zone.getOffset(local.getTimeInMillis()) / 3600000.0;

        double julian = julianDay(year, month, date) - longitude / (15 * 24);
        double declination = sunDeclination(julian);
        double equation = equationOfTime(julian);

        double noon = 12 + tz - longitude / 15.0 - equation;

        double fajrAngle, ishaAngle;
        int fixedIshaMinutes = 0;
        switch (method) {
            case METHOD_EGYPT: fajrAngle = 19.5; ishaAngle = 17.5; break;
            case METHOD_UMM_AL_QURA: fajrAngle = 18.5; ishaAngle = 0; fixedIshaMinutes = 90; break;
            case METHOD_MWL: fajrAngle = 18.0; ishaAngle = 17.0; break;
            case METHOD_ISNA: fajrAngle = 15.0; ishaAngle = 15.0; break;
            case METHOD_KARACHI: fajrAngle = 18.0; ishaAngle = 18.0; break;
            default: fajrAngle = 19.5; ishaAngle = 17.5; break;
        }

        double fajr = noon - hourAngle(fajrAngle, latitude, declination);
        double sunrise = noon - hourAngle(0.833, latitude, declination);
        double maghrib = noon + hourAngle(0.833, latitude, declination);
        double asr = noon + asrHourAngle(latitude, declination, hanafiAsr ? 2 : 1);
        double isha = fixedIshaMinutes > 0 ? maghrib + fixedIshaMinutes / 60.0 : noon + hourAngle(ishaAngle, latitude, declination);

        return new Times(minutes(fajr), minutes(sunrise), minutes(noon), minutes(asr), minutes(maghrib), minutes(isha));
    }

    private static int minutes(double hours) {
        if (Double.isNaN(hours)) return -1;
        hours = ((hours % 24) + 24) % 24;
        int total = (int) Math.round(hours * 60);
        return total % (24 * 60);
    }

    private static double hourAngle(double angle, double latitude, double declination) {
        double numerator = -Math.sin(Math.toRadians(angle))
                - Math.sin(Math.toRadians(latitude)) * Math.sin(Math.toRadians(declination));
        double denominator = Math.cos(Math.toRadians(latitude)) * Math.cos(Math.toRadians(declination));
        if (denominator == 0) return Double.NaN;
        double ratio = numerator / denominator;
        if (ratio > 1 || ratio < -1) return Double.NaN;
        return Math.toDegrees(Math.acos(ratio)) / 15.0;
    }

    /**
     * Asr is not a twilight angle: it is the moment the shadow of an object equals its own
     * length (factor 1) or twice its length (the Hanafi factor 2). So the altitude is a
     * real, positive angle and the sign in the hour-angle formula flips.
     */
    private static double asrHourAngle(double latitude, double declination, double shadowFactor) {
        double altitude = Math.toDegrees(Math.atan(1.0 / (shadowFactor + Math.tan(Math.toRadians(Math.abs(latitude - declination))))));
        double numerator = Math.sin(Math.toRadians(altitude))
                - Math.sin(Math.toRadians(latitude)) * Math.sin(Math.toRadians(declination));
        double denominator = Math.cos(Math.toRadians(latitude)) * Math.cos(Math.toRadians(declination));
        if (denominator == 0) return Double.NaN;
        double ratio = numerator / denominator;
        if (ratio > 1 || ratio < -1) return Double.NaN;
        return Math.toDegrees(Math.acos(ratio)) / 15.0;
    }

    private static double julianDay(int year, int month, int day) {
        if (month <= 2) { year -= 1; month += 12; }
        int a = year / 100;
        int b = 2 - a + a / 4;
        return Math.floor(365.25 * (year + 4716)) + Math.floor(30.6001 * (month + 1)) + day + b - 1524.5;
    }

    private static double sunDeclination(double julian) {
        double d = julian - 2451545.0;
        double g = Math.toRadians((357.529 + 0.98560028 * d) % 360);
        double q = (280.459 + 0.98564736 * d) % 360;
        double l = Math.toRadians((q + 1.915 * Math.sin(g) + 0.020 * Math.sin(2 * g)) % 360);
        double e = Math.toRadians(23.439 - 0.00000036 * d);
        return Math.toDegrees(Math.asin(Math.sin(e) * Math.sin(l)));
    }

    private static double equationOfTime(double julian) {
        double d = julian - 2451545.0;
        double g = Math.toRadians((357.529 + 0.98560028 * d) % 360);
        double q = (280.459 + 0.98564736 * d) % 360;
        double l = Math.toRadians((q + 1.915 * Math.sin(g) + 0.020 * Math.sin(2 * g)) % 360);
        double e = Math.toRadians(23.439 - 0.00000036 * d);
        double ra = Math.toDegrees(Math.atan2(Math.cos(e) * Math.sin(l), Math.cos(l))) / 15.0;
        double equation = q / 15.0 - ra;
        if (equation > 12) equation -= 24;
        if (equation < -12) equation += 24;
        return equation;
    }

    /** For checking by hand: java PrayerTimesCalculator 30.0444 31.2357 Africa/Cairo 5 */
    public static void main(String[] args) {
        double lat = Double.parseDouble(args[0]);
        double lon = Double.parseDouble(args[1]);
        TimeZone zone = TimeZone.getTimeZone(args[2]);
        int method = Integer.parseInt(args[3]);
        Calendar day = Calendar.getInstance(zone);
        if (args.length > 4) {
            String[] parts = args[4].split("-");
            day.set(Integer.parseInt(parts[0]), Integer.parseInt(parts[1]) - 1, Integer.parseInt(parts[2]));
        }
        Times times = compute(day, lat, lon, zone, method, false);
        System.out.printf("fajr %s sunrise %s dhuhr %s asr %s maghrib %s isha %s%n",
                format(times.fajr), format(times.sunrise), format(times.dhuhr),
                format(times.asr), format(times.maghrib), format(times.isha));
    }

    private static String format(int minutes) {
        if (minutes < 0) return "--";
        return String.format("%02d:%02d", minutes / 60, minutes % 60);
    }
}

package com.zad.almoslem;

import java.util.HashMap;
import java.util.Map;

/**
 * Coordinates for the cities the prayer screen offers, so times can be computed on the
 * phone with no network. Egypt's governorates come first because that is the default
 * country; the rest are the capitals the app already lists.
 */
final class CityCoordinates {
    private static final Map<String, double[]> POINTS = new HashMap<>();
    private static final Map<String, String> ZONES = new HashMap<>();

    static {
        // Egypt
        put("Cairo", 30.0444, 31.2357, "Africa/Cairo");
        put("Giza", 30.0131, 31.2089, "Africa/Cairo");
        put("Alexandria", 31.2001, 29.9187, "Africa/Cairo");
        put("Banha", 30.4667, 31.1833, "Africa/Cairo");
        put("Zagazig", 30.5877, 31.5020, "Africa/Cairo");
        put("Mansoura", 31.0409, 31.3785, "Africa/Cairo");
        put("Damanhur", 31.0341, 30.4682, "Africa/Cairo");
        put("Tanta", 30.7865, 31.0004, "Africa/Cairo");
        put("Shebin El-Kom", 30.5586, 31.0090, "Africa/Cairo");
        put("Kafr El Sheikh", 31.1107, 30.9388, "Africa/Cairo");
        put("Damietta", 31.4165, 31.8133, "Africa/Cairo");
        put("Port Said", 31.2653, 32.3019, "Africa/Cairo");
        put("Ismailia", 30.5965, 32.2715, "Africa/Cairo");
        put("Suez", 29.9668, 32.5498, "Africa/Cairo");
        put("Arish", 31.1316, 33.7984, "Africa/Cairo");
        put("El Tor", 28.2417, 33.6222, "Africa/Cairo");
        put("Beni Suef", 29.0661, 31.0994, "Africa/Cairo");
        put("Fayoum", 29.3084, 30.8428, "Africa/Cairo");
        put("Minya", 28.1099, 30.7503, "Africa/Cairo");
        put("Asyut", 27.1809, 31.1837, "Africa/Cairo");
        put("Sohag", 26.5591, 31.6957, "Africa/Cairo");
        put("Qena", 26.1551, 32.7160, "Africa/Cairo");
        put("Luxor", 25.6872, 32.6396, "Africa/Cairo");
        put("Aswan", 24.0889, 32.8998, "Africa/Cairo");
        put("Hurghada", 27.2579, 33.8116, "Africa/Cairo");
        put("Kharga", 25.4390, 30.5586, "Africa/Cairo");
        put("Marsa Matruh", 31.3543, 27.2373, "Africa/Cairo");
        // Capitals the app already offers
        put("Riyadh", 24.7136, 46.6753, "Asia/Riyadh");
        put("Dubai", 25.2048, 55.2708, "Asia/Dubai");
        put("Kuwait City", 29.3759, 47.9774, "Asia/Kuwait");
        put("Doha", 25.2854, 51.5310, "Asia/Qatar");
        put("Amman", 31.9454, 35.9284, "Asia/Amman");
        put("Beirut", 33.8938, 35.5018, "Asia/Beirut");
        put("Jerusalem", 31.7683, 35.2137, "Asia/Jerusalem");
        put("Rabat", 34.0209, -6.8416, "Africa/Casablanca");
        put("Algiers", 36.7538, 3.0588, "Africa/Algiers");
        put("Tunis", 36.8065, 10.1815, "Africa/Tunis");
        put("Istanbul", 41.0082, 28.9784, "Europe/Istanbul");
        put("Islamabad", 33.6844, 73.0479, "Asia/Karachi");
        put("New Delhi", 28.6139, 77.2090, "Asia/Kolkata");
        put("Jakarta", -6.2088, 106.8456, "Asia/Jakarta");
        put("Kuala Lumpur", 3.1390, 101.6869, "Asia/Kuala_Lumpur");
        put("London", 51.5074, -0.1278, "Europe/London");
        put("New York", 40.7128, -74.0060, "America/New_York");
        put("Toronto", 43.6532, -79.3832, "America/Toronto");
        put("Berlin", 52.5200, 13.4050, "Europe/Berlin");
        put("Paris", 48.8566, 2.3522, "Europe/Paris");
        put("Manama", 26.2285, 50.5860, "Asia/Bahrain");
        put("Muscat", 23.5880, 58.3829, "Asia/Muscat");
        put("Baghdad", 33.3152, 44.3661, "Asia/Baghdad");
        put("Damascus", 33.5138, 36.2765, "Asia/Damascus");
        put("Sanaa", 15.3694, 44.1910, "Asia/Aden");
        put("Tripoli", 32.8872, 13.1913, "Africa/Tripoli");
        put("Khartoum", 15.5007, 32.5599, "Africa/Khartoum");
        put("Dhaka", 23.8103, 90.4125, "Asia/Dhaka");
        put("Singapore", 1.3521, 103.8198, "Asia/Singapore");
        put("Tokyo", 35.6762, 139.6503, "Asia/Tokyo");
        put("Sydney", -33.8688, 151.2093, "Australia/Sydney");
        put("Johannesburg", -26.2041, 28.0473, "Africa/Johannesburg");
        put("Lagos", 6.5244, 3.3792, "Africa/Lagos");
        put("Moscow", 55.7558, 37.6173, "Europe/Moscow");
        put("Madrid", 40.4168, -3.7038, "Europe/Madrid");
        put("Rome", 41.9028, 12.4964, "Europe/Rome");
        put("Amsterdam", 52.3676, 4.9041, "Europe/Amsterdam");
        put("Stockholm", 59.3293, 18.0686, "Europe/Stockholm");
        put("Oslo", 59.9139, 10.7522, "Europe/Oslo");
    }

    private static void put(String city, double latitude, double longitude, String zone) {
        POINTS.put(city.toLowerCase(), new double[]{latitude, longitude});
        ZONES.put(city.toLowerCase(), zone);
    }

    private CityCoordinates() {}

    /** {latitude, longitude}, or null when the city is not in the table. */
    static double[] forCity(String city) {
        if (city == null) return null;
        return POINTS.get(city.trim().toLowerCase());
    }

    static String zoneFor(String city, String fallback) {
        if (city == null) return fallback;
        String zone = ZONES.get(city.trim().toLowerCase());
        return zone == null ? fallback : zone;
    }
}

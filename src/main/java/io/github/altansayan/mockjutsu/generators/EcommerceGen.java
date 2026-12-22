package io.github.altansayan.mockjutsu.generators;



import io.github.altansayan.mockjutsu.InvalidParameterException;
import io.github.altansayan.mockjutsu.UnknownDataTypeException;
import java.util.concurrent.ThreadLocalRandom;

public final class EcommerceGen {
    private EcommerceGen() {}

    private static final String[] PRODUCTS   = {
        "Wireless Headphones", "Mechanical Keyboard", "USB-C Hub", "LED Desk Lamp",
        "Ergonomic Mouse", "Laptop Stand", "Webcam HD", "Portable SSD",
        "Smart Watch", "Bluetooth Speaker", "Phone Case", "Screen Protector",
        "Gaming Chair", "Monitor Arm", "Cable Management Kit", "Power Bank",
        "Noise Cancelling Earbuds", "Graphic Tablet", "Drawing Pad", "Ring Light",
        "Action Camera", "Drone Mini", "VR Headset", "Smart Plug",
        "Robot Vacuum", "Air Purifier", "Coffee Maker", "Electric Kettle",
        "Standing Desk", "Mesh Wi-Fi System", "NAS Drive", "Raspberry Pi Kit"
    };
    private static final String[] CATEGORIES = {
        "Electronics", "Computers & Accessories", "Audio & Video", "Photography",
        "Gaming", "Office Supplies", "Home & Kitchen", "Health & Beauty",
        "Sports & Outdoors", "Books & Media", "Clothing", "Automotive",
        "Toys & Games", "Tools & Hardware", "Garden & Outdoor", "Pet Supplies"
    };
    private static final String SKU_ALPHA = "ABCDEFGHIJKLMNOPQRSTUVWXYZ";
    private static final String ORD_CHARS = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";

    // USPS IMpb tracking prefixes (USPS Publication 97, Appendix F)
    private static final String[] USPS_PREFIXES = {"92","94","70","93","95"};

    // Rating weighted distribution: weights for 1.0..5.0 in 0.5 steps
    // Python: weights=[1,2,3,4,8,12,20,25,25] → values=["1.0","1.5","2.0","2.5","3.0","3.5","4.0","4.5","5.0"]
    private static final double[] RATING_VALUES  = {1.0, 1.5, 2.0, 2.5, 3.0, 3.5, 4.0, 4.5, 5.0};
    private static final int[]    RATING_WEIGHTS = {1,   2,   3,   4,   8,   12,  20,  25,  25};

    public static String generate(String type, String locale) {
        return generate(type, locale, "");
    }

    public static String generate(String type, String locale, String qualifier) {
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        return switch (type) {
            case "product_name"    -> pick(rng, PRODUCTS);
            case "sku"             -> sku(rng);
            case "order_id"        -> orderId(rng);
            case "tracking_number" -> trackingNumber(rng, qualifier);
            case "category"        -> pick(rng, CATEGORIES);
            case "rating"          -> rating(rng);
            case "dhl_tracking"    -> dhlTracking(rng);
            default -> throw new UnknownDataTypeException("Unknown ecommerce type '" + type + "'");
        };
    }

    private static String trackingNumber(ThreadLocalRandom rng, String carrier) {
        return switch (carrier.toLowerCase(java.util.Locale.ROOT)) {
            case "fedex" -> fedexTracking(rng);
            case "ups"   -> upsTracking(rng);
            case "dhl"   -> dhlTracking(rng);
            case "usps", "" -> uspsTracking(rng);
            default -> throw new InvalidParameterException(
                "Unknown carrier '" + carrier + "'. Allowed: dhl, fedex, ups, usps");
        };
    }

    // FedEx Express: 11 digits + check digit — weights 3,1,7 repeating, sum mod 11, mod 10.
    // Source of both carrier algorithms: jkeen/tracking_number_data, verified with its sample numbers.
    private static String fedexTracking(ThreadLocalRandom rng) {
        StringBuilder sb = new StringBuilder(12);
        for (int i = 0; i < 11; i++) sb.append(rng.nextInt(10));
        return sb.append(fedexCheck(sb)).toString();
    }

    static int fedexCheck(CharSequence body) {
        int[] weights = {3, 1, 7};
        int sum = 0;
        for (int i = 0; i < 11; i++) sum += (body.charAt(i) - '0') * weights[i % 3];
        return sum % 11 % 10;
    }

    // UPS: 1Z + 6 shipper characters + 2-digit service + 7-digit package number + check digit = 18.
    private static String upsTracking(ThreadLocalRandom rng) {
        StringBuilder sb = new StringBuilder("1Z");
        for (int i = 0; i < 6; i++) sb.append(ORD_CHARS.charAt(rng.nextInt(ORD_CHARS.length())));
        for (int i = 0; i < 9; i++) sb.append(rng.nextInt(10));
        return sb.append(upsCheck(sb.substring(2))).toString();
    }

    /** Letters count as (ASCII − 3) mod 10; every second character counts twice; mod 10. */
    static int upsCheck(String body) {
        int sum = 0;
        for (int i = 0; i < body.length(); i++) {
            char c = body.charAt(i);
            int v = c <= '9' ? c - '0' : (c - 3) % 10;
            sum += i % 2 == 0 ? v : 2 * v;
        }
        return (10 - sum % 10) % 10;
    }

    // SKU: {2-4 uppercase letters}-{4-8 digits}
    private static String sku(ThreadLocalRandom rng) {
        int letterLen = 2 + rng.nextInt(3); // 2-4
        int digitLen  = 4 + rng.nextInt(5); // 4-8
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < letterLen; i++) sb.append(SKU_ALPHA.charAt(rng.nextInt(26)));
        sb.append('-');
        for (int i = 0; i < digitLen; i++) sb.append(rng.nextInt(10));
        return sb.toString();
    }

    // order_id: ORD-{8-12 alphanumeric, CSPRNG}
    private static String orderId(ThreadLocalRandom rng) {
        int len = 8 + rng.nextInt(5); // 8-12
        StringBuilder sb = new StringBuilder("ORD-");
        for (int i = 0; i < len; i++) sb.append(ORD_CHARS.charAt(rng.nextInt(ORD_CHARS.length())));
        return sb.toString();
    }

    // USPS IMpb: {prefix(2)}{19 digits}{MOD 10 check digit} = 22 chars.
    // Check digit per USPS Publication 199 v29 §4.6 — from the right, even positions ×3,
    // odd positions ×1 (GS1 weighting), NOT Luhn. Worked example: 9212391234567812345670.
    private static String uspsTracking(ThreadLocalRandom rng) {
        String prefix = USPS_PREFIXES[rng.nextInt(USPS_PREFIXES.length)];
        StringBuilder sb = new StringBuilder(prefix);
        for (int i = 0; i < 19; i++) sb.append(rng.nextInt(10));
        sb.append(uspsMod10(sb.toString()));
        return sb.toString();
    }

    /** USPS Publication 199 §4.6 MOD 10 over the payload (check digit excluded). */
    static int uspsMod10(String payload) {
        int even = 0, odd = 0;
        for (int i = payload.length() - 1, pos = 0; i >= 0; i--, pos++) {
            int d = payload.charAt(i) - '0';
            if (pos % 2 == 0) even += d; else odd += d;
        }
        return (10 - (even * 3 + odd) % 10) % 10;
    }

    // DHL: JD{8 digits}{Luhn check digit} — check digit computed over the 8 digits only
    private static String dhlTracking(ThreadLocalRandom rng) {
        StringBuilder body = new StringBuilder(8);
        for (int i = 0; i < 8; i++) body.append(rng.nextInt(10));
        return "JD" + body + luhnCheck(body.toString());
    }

    // Weighted rating
    private static String rating(ThreadLocalRandom rng) {
        int total = 0;
        for (int w : RATING_WEIGHTS) total += w;
        int r = rng.nextInt(total);
        int cum = 0;
        for (int i = 0; i < RATING_WEIGHTS.length; i++) {
            cum += RATING_WEIGHTS[i];
            if (r < cum) return String.format(java.util.Locale.US, "%.1f", RATING_VALUES[i]);
        }
        return "5.0";
    }

    // Luhn check digit
    private static int luhnCheck(String digits) {
        int sum = 0;
        boolean alt = true;
        for (int i = digits.length() - 1; i >= 0; i--) {
            int d = digits.charAt(i) - '0';
            if (alt) { d *= 2; if (d > 9) d -= 9; }
            sum += d;
            alt = !alt;
        }
        return (10 - (sum % 10)) % 10;
    }

    private static <T> T pick(ThreadLocalRandom rng, T[] arr) { return arr[rng.nextInt(arr.length)]; }
}

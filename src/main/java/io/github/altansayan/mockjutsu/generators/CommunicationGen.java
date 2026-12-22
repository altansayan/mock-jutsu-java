package io.github.altansayan.mockjutsu.generators;


import io.github.altansayan.mockjutsu.UnknownDataTypeException;
import java.util.concurrent.ThreadLocalRandom;

/** Communication — phone, email, address, plate. Mirrors communication.py. */
public final class CommunicationGen {

    private CommunicationGen() {}

    private static final java.util.Map<String, String[]> CITIES = java.util.Map.of(
        "TR", new String[]{"İstanbul","Ankara","İzmir","Bursa","Antalya","Adana","Konya","Gaziantep"},
        "US", new String[]{"New York","Los Angeles","Chicago","Houston","Phoenix","Philadelphia","San Antonio","Dallas"},
        "UK", new String[]{"London","Birmingham","Manchester","Leeds","Glasgow","Liverpool","Bristol","Sheffield"},
        "DE", new String[]{"Berlin","Hamburg","München","Köln","Frankfurt","Stuttgart","Düsseldorf","Leipzig"},
        "FR", new String[]{"Paris","Marseille","Lyon","Toulouse","Nice","Nantes","Strasbourg","Montpellier"},
        "RU", new String[]{"Москва","Санкт-Петербург","Новосибирск","Екатеринбург","Казань","Нижний Новгород"}
    );

    private static final java.util.Map<String, String[]> STREETS = java.util.Map.of(
        "TR", new String[]{"Atatürk Caddesi","İstiklal Caddesi","Bağdat Caddesi","Şair Nefi Sokak","Nispetiye Caddesi","Cumhuriyet Caddesi","Halaskargazi Caddesi"},
        "US", new String[]{"Main Street","Oak Avenue","Maple Drive","Broadway","5th Avenue","Park Lane","Elm Street","Cedar Road"},
        "UK", new String[]{"High Street","Church Road","Victoria Road","Green Lane","Station Road","King Street","Queen Street","Mill Road"},
        "DE", new String[]{"Hauptstraße","Bahnhofstraße","Kirchenstraße","Schillerstraße","Goethestraße","Friedrichstraße","Wilhelmstraße"},
        "FR", new String[]{"Rue de la Paix","Avenue des Champs-Élysées","Boulevard Saint-Germain","Rue Victor Hugo","Rue de Rivoli","Avenue Montaigne"},
        "RU", new String[]{"Улица Ленина","Проспект Мира","Улица Пушкина","Невский проспект","Тверская улица","Арбат","Садовая улица"}
    );

    /** National destination codes (trunk 0 dropped) and the subscriber length that follows each. */
    private static final class PhoneData {
        final String prefix;
        final String[] carriers;
        final int[] localLens;
        PhoneData(String prefix, String[] carriers, int... localLens) {
            this.prefix = prefix; this.carriers = carriers; this.localLens = localLens;
        }
    }
    private static final java.util.Map<String, PhoneData> PHONE_DATA = new java.util.HashMap<>();
    static {
        // Allocated mobile ranges per national plan (BTK, NANPA, Ofcom, BNetzA, ARCEP, Rossvyaz).
        // NPA 555 is not an area code; 07911/07700 have unallocated blocks; 0151/0176 take 8 digits;
        // FR 070–072 are not allocated.
        PHONE_DATA.put("TR", new PhoneData("+90", new String[]{"532","533","542","544","505","506"}, 7, 7, 7, 7, 7, 7));
        PHONE_DATA.put("US", new PhoneData("+1",  new String[]{"212","310","415","718","312","646"}, 7, 7, 7, 7, 7, 7));
        PHONE_DATA.put("UK", new PhoneData("+44", new String[]{"7900","7800","7712","7490","7550"}, 6, 6, 6, 6, 6));
        PHONE_DATA.put("DE", new PhoneData("+49", new String[]{"151","160","170","171","176"}, 8, 7, 7, 7, 8));
        PHONE_DATA.put("FR", new PhoneData("+33", new String[]{"60","61","62","64","65","66","67","68","73","74","75","76","77","78"},
                                           7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7, 7));
        PHONE_DATA.put("RU", new PhoneData("+7",  new String[]{"916","999","903","917","926"}, 7, 7, 7, 7, 7));
    }

    private static final java.util.Map<String, String[]> EMAIL_DOMAINS = java.util.Map.of(
        // Only names reserved by RFC 2606 §3: test mail can never reach a real mailbox.
        "TR", new String[]{"posta.example.com","eposta.example.net","ornek.example.org"},
        "US", new String[]{"mail.example.com","inbox.example.net","sample.example.org"},
        "UK", new String[]{"post.example.com","mailbox.example.net","sample.example.org"},
        "DE", new String[]{"post.example.com","muster.example.net","beispiel.example.org"},
        "FR", new String[]{"courriel.example.com","exemple.example.net","boite.example.org"},
        "RU", new String[]{"pochta.example.com","primer.example.net","yaschik.example.org"}
    );
    private static final String[] EMAIL_PREFIXES = {"user","test","mock","dev","demo","sandbox","ninja"};

    private static final String[] TR_PLATE_REGIONS;
    static {
        TR_PLATE_REGIONS = new String[81];
        for (int i = 1; i <= 81; i++) TR_PLATE_REGIONS[i - 1] = String.format(java.util.Locale.ROOT, "%02d", i);
    }
    private static final String[] RU_PLATE_REGIONS = {"77","78","99","197","199"};
    private static final String[] DE_PLATE_REGIONS = {"B","M","H","HH","S","K"};

    private static final String UK_PLATE_LETTERS = "ABCEGHJKLMNOPRSTWXYZ";
    private static final String UK_PLATE_RAND     = "ABCDEFGHJKLMNOPRSTUVWXYZ";   // DVLA: no I or Q
    private static final String RU_PLATE_CHARS    = "ABEKMHOPCTYX";
    private static final String US_PLATE_LETTERS  = "ABCDEFGHIJKLMNOPQRSTUVWXYZ";
    private static final String FR_PLATE_LETTERS  = "ABCDEFGHJKLMNPQRSTVWXYZ";   // SIV: no I, O, U
    private static final String DE_PLATE_LETTERS  = "ABCDEFGHIJKLMNOPQRSTUVWXYZ";
    private static final String TR_PLATE_LETTERS  = "ABCDEFGHJKLMNPRSTUVYZ";

    public static String generate(String type, String locale) {
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        return switch (type) {
            case "phone"         -> phone(rng, locale);
            case "phone_country" -> phoneAtomic(rng, locale, "country");
            case "phone_area"    -> phoneAtomic(rng, locale, "area");
            case "phone_local"   -> phoneAtomic(rng, locale, "local");
            case "address_city"  -> city(rng, locale);
            case "address_street"-> street(rng, locale);
            case "address_district" -> city(rng, locale);
            case "address_neighborhood" -> city(rng, locale) + " " + rng.nextInt(1, 21) + ". Mahalle";
            case "address_full"  -> addressFull(rng, locale);
            case "postalcode"    -> postalCode(rng, locale);
            case "plate"         -> plate(rng, locale);
            case "email"         -> email(rng, locale);
            default              -> throw new UnknownDataTypeException("Unknown comm type '" + type + "'");
        };
    }

    // ── Phone ─────────────────────────────────────────────────────────────────

    private static PhoneData phoneData(String locale) {
        return PHONE_DATA.getOrDefault(locale, PHONE_DATA.get("TR"));
    }

    private static String randomDigits(ThreadLocalRandom rng, int n) {
        StringBuilder sb = new StringBuilder(n);
        for (int i = 0; i < n; i++) sb.append(rng.nextInt(10));
        return sb.toString();
    }

    static String phone(ThreadLocalRandom rng, String locale) {
        PhoneData d = phoneData(locale);
        int i = rng.nextInt(d.carriers.length);
        String local = randomDigits(rng, d.localLens[i]);
        if ("US".equals(locale)) local = (rng.nextInt(2, 10)) + local.substring(1);   // NANP exchange starts 2–9
        return d.prefix + d.carriers[i] + local;
    }

    private static String phoneAtomic(ThreadLocalRandom rng, String locale, String which) {
        PhoneData d = phoneData(locale);
        return switch (which) {
            case "country" -> d.prefix;
            case "area"    -> pick(rng, d.carriers);
            default        -> randomDigits(rng, d.localLens[rng.nextInt(d.localLens.length)]);
        };
    }

    // ── Address ───────────────────────────────────────────────────────────────

    static String city(ThreadLocalRandom rng, String locale) {
        String[] pool = CITIES.getOrDefault(locale, CITIES.get("TR"));
        return pick(rng, pool);
    }

    private static String street(ThreadLocalRandom rng, String locale) {
        String[] pool = STREETS.getOrDefault(locale, STREETS.get("TR"));
        return pick(rng, pool);
    }

    private static String addressFull(ThreadLocalRandom rng, String locale) {
        String c = city(rng, locale);
        String s = street(rng, locale);
        int no = rng.nextInt(1, 201);
        return c + ", " + s + " No:" + no;
    }

    // ── Postal code ───────────────────────────────────────────────────────────

    static String postalCode(ThreadLocalRandom rng, String locale) {
        return switch (locale) {
            case "TR" -> {
                String[] prefixes = {"06","16","34","35","41","42"};
                yield pick(rng, prefixes) + (rng.nextInt(900) + 100);
            }
            case "UK" -> {
                // Royal Mail PAF: London districts that exist as plain numbers; inward letters never C I K M O V
                String[] areas = {"E","N","NW","SE","SW","W"};
                int[][] range = {{2, 18}, {2, 22}, {2, 11}, {2, 28}, {2, 20}, {2, 14}};
                int a = rng.nextInt(areas.length);
                String letters = randomFrom(rng, "ABDEFGHJLNPQRSTUWXYZ", 2);
                yield areas[a] + rng.nextInt(range[a][0], range[a][1] + 1) + " " + rng.nextInt(10) + letters;
            }
            case "FR" -> {
                // La Poste: department 01–95 (96 does not exist) or overseas 971–976
                int[] overseas = {971, 972, 973, 974, 976};
                int k = rng.nextInt(95 + overseas.length);
                yield k < 95 ? String.format(java.util.Locale.ROOT, "%02d%03d", k + 1, rng.nextInt(1000))
                             : String.format(java.util.Locale.ROOT, "%d%02d", overseas[k - 95], rng.nextInt(100));
            }
            case "RU" -> String.valueOf(rng.nextInt(101000, 695000));   // 101000 Moscow … 694xxx Sakhalin
            default   -> String.valueOf(rng.nextInt(90000) + 10000);
        };
    }

    // ── License Plate ─────────────────────────────────────────────────────────

    private static String plate(ThreadLocalRandom rng, String locale) {
        return switch (locale) {
            case "TR" -> {
                String city = pick(rng, TR_PLATE_REGIONS);
                // KTY: 1 letter → 4–5 digits, 2 letters → 3–4, 3 letters → 2–3
                int nl = rng.nextInt(3) + 1;
                String letters = randomFrom(rng, TR_PLATE_LETTERS, nl);
                int nd = new int[][]{{4, 5}, {3, 4}, {2, 3}}[nl - 1][rng.nextInt(2)];
                yield city + " " + letters + " " + rng.nextInt((int) Math.pow(10, nd - 1), (int) Math.pow(10, nd));
            }
            case "UK" -> {
                String region = randomFrom(rng, UK_PLATE_LETTERS, 1) + randomFrom(rng, UK_PLATE_LETTERS, 1);
                String[] ages = {"23","73","24","74"};
                String age = pick(rng, ages);
                String rand = randomFrom(rng, UK_PLATE_RAND, 3);
                yield region + age + " " + rand;
            }
            case "DE" -> {
                String city = pick(rng, DE_PLATE_REGIONS);
                String letters = randomFrom(rng, DE_PLATE_LETTERS, rng.nextInt(2) + 1);
                yield city + "-" + letters + " " + (rng.nextInt(9999) + 1);
            }
            case "FR" -> {
                String l1, l2;
                do {   // SIV: 'SS' never used, 'WW' reserved for temporary plates
                    l1 = randomFrom(rng, FR_PLATE_LETTERS, 2);
                    l2 = randomFrom(rng, FR_PLATE_LETTERS, 2);
                } while (l1.equals("SS") || l2.equals("SS") || l1.equals("WW"));
                yield l1 + "-" + (rng.nextInt(900) + 100) + "-" + l2;
            }
            case "RU" -> {
                String region = pick(rng, RU_PLATE_REGIONS);
                String c1 = randomFrom(rng, RU_PLATE_CHARS, 1);
                String c2 = randomFrom(rng, RU_PLATE_CHARS, 2);
                yield c1 + (rng.nextInt(900) + 100) + c2 + " " + region;
            }
            case "US" -> String.valueOf(rng.nextInt(9) + 1) + randomFrom(rng, US_PLATE_LETTERS, 3) + (rng.nextInt(900) + 100);
            default   -> "PLATE-123";
        };
    }

    private static String randomFrom(ThreadLocalRandom rng, String chars, int len) {
        StringBuilder sb = new StringBuilder(len);
        for (int i = 0; i < len; i++) sb.append(chars.charAt(rng.nextInt(chars.length())));
        return sb.toString();
    }

    // ── Email ─────────────────────────────────────────────────────────────────

    static String email(ThreadLocalRandom rng, String locale) {
        String[] domains = EMAIL_DOMAINS.getOrDefault(locale, EMAIL_DOMAINS.get("TR"));
        String prefix = pick(rng, EMAIL_PREFIXES);
        int num = rng.nextInt(9_999_900) + 100;
        return prefix + num + "@" + pick(rng, domains);
    }

    private static <T> T pick(ThreadLocalRandom rng, T[] arr) {
        return arr[rng.nextInt(arr.length)];
    }
}

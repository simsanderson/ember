package app.ember.launcher;

/** NASA's Astronomy Picture of the Day as a picture source. Pure Java. */
final class Nasa {
    private Nasa() { }

    static final String SPEC = "nasa:apod";
    /** Twelve random entries; DEMO_KEY is NASA's public key for light use. */
    static final String API = "https://api.nasa.gov/planetary/apod?api_key=DEMO_KEY&count=12&thumbs=false";

    static boolean is(String spec) { return SPEC.equals(spec); }

    /** Only pictures NASA hosts itself. */
    static boolean trusted(String url) { return url != null && url.startsWith("https://apod.nasa.gov/"); }
}

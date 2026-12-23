package app.ember.launcher;

/** Packs circles outward from the middle of a box. Largest first. Pure Java. */
final class Pack {
    /** @return {x, y, r} per radius, scaled to fit inside w by h. */
    static float[][] pack(float[] radii, float w, float h, float gap, float maxScale) {
        int n = radii.length;
        float[][] p = new float[n][3];
        if (n == 0 || w <= 0 || h <= 0) return p;
        // Stretch the spiral to the box shape so the cluster fills tall screens.
        double sx = Math.min(1.0, w / (double) h), sy = Math.min(1.0, h / (double) w);
        for (int i = 0; i < n; i++) {
            float r = radii[i];
            for (int step = 0; ; step++) {
                double a = step * 0.35, d = step * 0.006;
                float x = (float) (Math.cos(a - Math.PI / 2) * d * sx);
                float y = (float) (Math.sin(a - Math.PI / 2) * d * sy);
                boolean free = true;
                for (int j = 0; j < i; j++) {
                    float dx = x - p[j][0], dy = y - p[j][1], min = r + p[j][2] + gap;
                    if (dx * dx + dy * dy < min * min) { free = false; break; }
                }
                if (free) { p[i][0] = x; p[i][1] = y; p[i][2] = r; break; }
            }
        }
        float l = Float.MAX_VALUE, t = Float.MAX_VALUE, rr = -Float.MAX_VALUE, b = -Float.MAX_VALUE;
        for (float[] c : p) {
            l = Math.min(l, c[0] - c[2]); rr = Math.max(rr, c[0] + c[2]);
            t = Math.min(t, c[1] - c[2]); b = Math.max(b, c[1] + c[2]);
        }
        float s = Math.min(maxScale, Math.min(w / (rr - l), h / (b - t)));
        for (float[] c : p) {
            c[0] = w / 2 + (c[0] - (l + rr) / 2) * s;
            c[1] = h / 2 + (c[1] - (t + b) / 2) * s;
            c[2] *= s;
        }
        return p;
    }
}

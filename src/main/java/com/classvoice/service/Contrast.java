package com.classvoice.service;

/** WCAG 2.x colour maths, written to give the same numbers as the front end (theme.js and the colour studio). */
public final class Contrast {

    private Contrast() { }

    /** mix(a, b, k): per 8-bit channel round(a + (b - a) * k), upper-case #RRGGBB. */
    public static String mix(String a, String b, double k) {
        int[] x = rgb(a);
        int[] y = rgb(b);
        StringBuilder out = new StringBuilder("#");
        for (int i = 0; i < 3; i++) {
            long v = Math.round(x[i] + (y[i] - x[i]) * k);
            out.append(String.format("%02X", v));
        }
        return out.toString();
    }

    public static double luminance(String hex) {
        int[] c = rgb(hex);
        double r = linear(c[0]);
        double g = linear(c[1]);
        double b = linear(c[2]);
        return 0.2126 * r + 0.7152 * g + 0.0722 * b;
    }

    /** (L1 + 0.05) / (L2 + 0.05) with L1 the larger. */
    public static double ratio(String a, String b) {
        double la = luminance(a);
        double lb = luminance(b);
        double hi = Math.max(la, lb);
        double lo = Math.min(la, lb);
        return (hi + 0.05) / (lo + 0.05);
    }

    private static double linear(int channel) {
        double c = channel / 255.0;
        return c <= 0.03928 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
    }

    private static int[] rgb(String hex) {
        return new int[] {
            Integer.parseInt(hex.substring(1, 3), 16),
            Integer.parseInt(hex.substring(3, 5), 16),
            Integer.parseInt(hex.substring(5, 7), 16)
        };
    }
}

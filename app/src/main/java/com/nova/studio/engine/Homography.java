package com.nova.studio.engine;

/** Perspective correction: maps the output rectangle onto a user-dragged quad. */
public final class Homography {

    private Homography() {
    }

    /**
     * Matrix mapping the rectangle (0,0)-(w,h) onto the quad, given as
     * {x0,y0, x1,y1, x2,y2, x3,y3} in image coordinates: top-left, top-right,
     * bottom-right, bottom-left. Returns a row-major 3x3 with m[8] = 1.
     */
    public static double[] rectToQuad(double w, double h, float[] quad) {
        double[] x = {0, w, w, 0};
        double[] y = {0, 0, h, h};
        double[][] m = new double[8][9];
        for (int i = 0; i < 4; i++) {
            double px = x[i], py = y[i];
            double u = quad[i * 2], v = quad[i * 2 + 1];
            m[i * 2] = new double[]{px, py, 1, 0, 0, 0, -px * u, -py * u, u};
            m[i * 2 + 1] = new double[]{0, 0, 0, px, py, 1, -px * v, -py * v, v};
        }
        double[] s = solve(m);
        return new double[]{s[0], s[1], s[2], s[3], s[4], s[5], s[6], s[7], 1.0};
    }

    private static double[] solve(double[][] a) {
        int n = 8;
        for (int col = 0; col < n; col++) {
            int pivot = col;
            for (int r = col + 1; r < n; r++) {
                if (Math.abs(a[r][col]) > Math.abs(a[pivot][col])) pivot = r;
            }
            double[] tmp = a[col];
            a[col] = a[pivot];
            a[pivot] = tmp;
            double d = a[col][col];
            if (Math.abs(d) < 1e-12) return identity();
            for (int c = col; c <= n; c++) a[col][c] /= d;
            for (int r = 0; r < n; r++) {
                if (r == col) continue;
                double f = a[r][col];
                if (f == 0) continue;
                for (int c = col; c <= n; c++) a[r][c] -= f * a[col][c];
            }
        }
        double[] out = new double[n];
        for (int i = 0; i < n; i++) out[i] = a[i][n];
        return out;
    }

    private static double[] identity() {
        return new double[]{1, 0, 0, 0, 1, 0, 0, 0};
    }

    public static boolean apply(double[] m, double x, double y, double[] out) {
        double d = m[6] * x + m[7] * y + m[8];
        if (Math.abs(d) < 1e-9) return false;
        out[0] = (m[0] * x + m[1] * y + m[2]) / d;
        out[1] = (m[3] * x + m[4] * y + m[5]) / d;
        return true;
    }

    public static boolean isNeutral(float[] quad, int w, int h, float tol) {
        if (quad == null) return true;
        float[] want = {0, 0, w, 0, w, h, 0, h};
        for (int i = 0; i < 8; i++) {
            if (Math.abs(quad[i] - want[i]) > tol) return false;
        }
        return true;
    }
}

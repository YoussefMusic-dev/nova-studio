package com.nova.studio.engine;

/**
 * Tone curves. Each channel holds up to 10 control points in 0..1 and renders a
 * 256 entry lookup table with monotone cubic interpolation (no overshoot, so a
 * curve can never ring or invert).
 */
public final class Curve {

    public static final int MAX_POINTS = 10;

    public static final class Channel {
        public int count = 2;
        public final float[] xs = new float[MAX_POINTS];
        public final float[] ys = new float[MAX_POINTS];

        public Channel() {
            reset();
        }

        public void reset() {
            count = 2;
            xs[0] = 0f; ys[0] = 0f;
            xs[1] = 1f; ys[1] = 1f;
        }

        public boolean isIdentity() {
            return count == 2 && xs[0] == 0f && ys[0] == 0f && xs[1] == 1f && ys[1] == 1f;
        }

        public Channel copy() {
            Channel c = new Channel();
            c.count = count;
            System.arraycopy(xs, 0, c.xs, 0, count);
            System.arraycopy(ys, 0, c.ys, 0, count);
            return c;
        }

        /** Adds a point, keeping the array sorted by x. Returns its index, or -1 when full. */
        public int add(float x, float y) {
            if (count >= MAX_POINTS) return -1;
            int i = count;
            while (i > 0 && xs[i - 1] > x) {
                xs[i] = xs[i - 1];
                ys[i] = ys[i - 1];
                i--;
            }
            xs[i] = clamp01(x);
            ys[i] = clamp01(y);
            count++;
            return i;
        }

        /** Moves one point, keeping it between its neighbours. End points keep x fixed. */
        public void move(int index, float x, float y) {
            if (index < 0 || index >= count) return;
            if (index == 0) {
                xs[0] = 0f;
            } else if (index == count - 1) {
                xs[count - 1] = 1f;
            } else {
                float lo = xs[index - 1] + 0.01f;
                float hi = xs[index + 1] - 0.01f;
                xs[index] = Math.max(lo, Math.min(hi, x));
            }
            ys[index] = clamp01(y);
        }

        public void remove(int index) {
            if (index <= 0 || index >= count - 1) return;
            for (int i = index; i < count - 1; i++) {
                xs[i] = xs[i + 1];
                ys[i] = ys[i + 1];
            }
            count--;
        }

        /** 256 entry lookup table. */
        public int[] lut() {
            int[] out = new int[256];
            if (isIdentity()) {
                for (int i = 0; i < 256; i++) out[i] = i;
                return out;
            }
            int n = count;
            float[] d = new float[n - 1];
            for (int i = 0; i < n - 1; i++) {
                float dx = xs[i + 1] - xs[i];
                d[i] = dx <= 1e-6f ? 0f : (ys[i + 1] - ys[i]) / dx;
            }
            float[] m = new float[n];
            m[0] = d[0];
            m[n - 1] = d[n - 2];
            for (int i = 1; i < n - 1; i++) {
                if (d[i - 1] * d[i] <= 0f) {
                    m[i] = 0f;
                } else {
                    m[i] = (d[i - 1] + d[i]) / 2f;
                }
            }
            for (int i = 0; i < n - 1; i++) {
                if (d[i] == 0f) {
                    m[i] = 0f;
                    m[i + 1] = 0f;
                    continue;
                }
                float a = m[i] / d[i];
                float b = m[i + 1] / d[i];
                float s = a * a + b * b;
                if (s > 9f) {
                    float t = 3f / (float) Math.sqrt(s);
                    m[i] = t * a * d[i];
                    m[i + 1] = t * b * d[i];
                }
            }
            for (int i = 0; i < 256; i++) {
                float x = i / 255f;
                float y = eval(x, n, d, m);
                int v = (int) (y * 255f + 0.5f);
                out[i] = v < 0 ? 0 : (v > 255 ? 255 : v);
            }
            return out;
        }

        private float eval(float x, int n, float[] d, float[] m) {
            if (x <= xs[0]) return ys[0];
            if (x >= xs[n - 1]) return ys[n - 1];
            int i = 0;
            while (i < n - 2 && x > xs[i + 1]) i++;
            float h = xs[i + 1] - xs[i];
            if (h <= 1e-6f) return ys[i];
            float t = (x - xs[i]) / h;
            float t2 = t * t;
            float t3 = t2 * t;
            float h00 = 2 * t3 - 3 * t2 + 1;
            float h10 = t3 - 2 * t2 + t;
            float h01 = -2 * t3 + 3 * t2;
            float h11 = t3 - t2;
            return h00 * ys[i] + h10 * h * m[i] + h01 * ys[i + 1] + h11 * h * m[i + 1];
        }

        private static float clamp01(float v) {
            return v < 0f ? 0f : (v > 1f ? 1f : v);
        }
    }

    public final Channel master = new Channel();
    public final Channel red = new Channel();
    public final Channel green = new Channel();
    public final Channel blue = new Channel();

    public boolean isIdentity() {
        return master.isIdentity() && red.isIdentity() && green.isIdentity() && blue.isIdentity();
    }

    public void reset() {
        master.reset();
        red.reset();
        green.reset();
        blue.reset();
    }

    public Curve copy() {
        Curve c = new Curve();
        copyInto(master, c.master);
        copyInto(red, c.red);
        copyInto(green, c.green);
        copyInto(blue, c.blue);
        return c;
    }

    private static void copyInto(Channel from, Channel to) {
        to.count = from.count;
        System.arraycopy(from.xs, 0, to.xs, 0, from.count);
        System.arraycopy(from.ys, 0, to.ys, 0, from.count);
    }
}

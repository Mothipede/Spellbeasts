package kit;

/** A 3x4 affine transform, applied to column vectors. */
public final class Xf {
    public final double[] m;

    private Xf(double... m) { this.m = m; }

    public static Xf move(double x, double y, double z) { return new Xf(1, 0, 0, x, 0, 1, 0, y, 0, 0, 1, z); }

    public static Xf scale(double x, double y, double z) { return new Xf(x, 0, 0, 0, 0, y, 0, 0, 0, 0, z, 0); }

    /** Same order as the game's ModelPart: Z times Y times X, angles in radians. */
    public static Xf rotZYX(double rx, double ry, double rz) {
        double cx = Math.cos(rx), sx = Math.sin(rx), cy = Math.cos(ry), sy = Math.sin(ry), cz = Math.cos(rz), sz = Math.sin(rz);
        Xf x = new Xf(1, 0, 0, 0, 0, cx, -sx, 0, 0, sx, cx, 0);
        Xf y = new Xf(cy, 0, sy, 0, 0, 1, 0, 0, -sy, 0, cy, 0);
        Xf z = new Xf(cz, -sz, 0, 0, sz, cz, 0, 0, 0, 0, 1, 0);
        return z.mul(y).mul(x);
    }

    public Xf mul(Xf o) {
        double[] a = m, b = o.m, r = new double[12];
        for (int i = 0; i < 3; i++) {
            for (int j = 0; j < 4; j++) {
                r[i * 4 + j] = a[i * 4] * b[j] + a[i * 4 + 1] * b[4 + j] + a[i * 4 + 2] * b[8 + j] + (j == 3 ? a[i * 4 + 3] : 0);
            }
        }
        return new Xf(r);
    }

    public double[] point(double x, double y, double z) {
        return new double[] {
            m[0] * x + m[1] * y + m[2] * z + m[3],
            m[4] * x + m[5] * y + m[6] * z + m[7],
            m[8] * x + m[9] * y + m[10] * z + m[11]};
    }

    public double[] point(double[] p) { return point(p[0], p[1], p[2]); }

    /** A direction, brought to length 1. */
    public double[] dir(double x, double y, double z) {
        double a = m[0] * x + m[1] * y + m[2] * z, b = m[4] * x + m[5] * y + m[6] * z, c = m[8] * x + m[9] * y + m[10] * z;
        double l = Math.max(1e-9, Math.sqrt(a * a + b * b + c * c));
        return new double[] {a / l, b / l, c / l};
    }

    public Xf inverse() {
        double a = m[0], b = m[1], c = m[2], d = m[4], e = m[5], f = m[6], g = m[8], h = m[9], i = m[10];
        double det = a * (e * i - f * h) - b * (d * i - f * g) + c * (d * h - e * g);
        double[] r = {(e * i - f * h) / det, (c * h - b * i) / det, (b * f - c * e) / det, 0,
            (f * g - d * i) / det, (a * i - c * g) / det, (c * d - a * f) / det, 0,
            (d * h - e * g) / det, (b * g - a * h) / det, (a * e - b * d) / det, 0};
        for (int k = 0; k < 3; k++) r[k * 4 + 3] = -(r[k * 4] * m[3] + r[k * 4 + 1] * m[7] + r[k * 4 + 2] * m[11]);
        return new Xf(r);
    }
}

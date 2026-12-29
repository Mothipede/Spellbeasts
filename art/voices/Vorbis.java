package voices;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.PriorityQueue;

/**
 * Writes OGG Vorbis, the only sound format the game loads. Just enough of an encoder for short mono sounds: one block size,
 * one floor, one residue, and code books counted from the sound itself. Follows the "Vorbis I specification" of Xiph.org,
 * whose section numbers stand at the parts where the decoder must be matched exactly.
 */
final class Vorbis {
    /** Samples in a block, half of them new. 32 ms at 32 kHz: short enough that a bite doesn't smear, long enough for a tone. */
    private static final int BLOCK = 1024, HALF = BLOCK / 2;
    /** Coefficients that share a quantiser class. */
    private static final int PARTITION = 16, PARTITIONS = HALF / PARTITION, PER_WORD = 4;
    /** Coefficients from here up are left out: at 32 kHz, everything above 11 kHz. There is only hiss, and it would take a fifth of each file. */
    private static final int TOP = 352;
    /** Largest value and vector length of the residue books. Class 0 has no book, because all its values are 0. */
    private static final int[] PEAK = {0, 1, 2, 7, 127}, DIM = {0, 4, 2, 2, 1};
    private static final int CLASSES = PEAK.length;
    /** The floor's steps are 4 entries of the decibel table, 2.2 dB. */
    private static final int MULTIPLIER = 4, RANGE = 64;
    /** Where the floor has its corners, close together at the bottom like the ear's bands. In the order in which they are coded. */
    private static final int[] POSTS = {0, HALF, 64, 16, 160, 256, 6, 32, 108, 208, 330, 3, 10, 22, 46, 84, 132, 184, 290, 400};
    private static final int FLOOR_CLASS_DIM = 6;

    private static final double[] WINDOW = new double[BLOCK];
    private static final double[] COSINES = new double[4 * BLOCK];
    /** Steps of 0.547 dB up to 1: section 10.1. */
    private static final double[] DECIBELS = new double[256];

    static {
        for (int i = 0; i < BLOCK; i++) {
            double s = Math.sin(Math.PI * (i + 0.5) / BLOCK);
            WINDOW[i] = Math.sin(Math.PI / 2 * s * s);
        }
        for (int i = 0; i < COSINES.length; i++) COSINES[i] = Math.cos(2 * Math.PI * i / COSINES.length);
        for (int i = 0; i < 256; i++) DECIBELS[i] = Math.pow(1.0649863, i - 255);
    }

    /** Bits, lowest first. */
    private static final class Bits {
        private final ByteArrayOutputStream out = new ByteArrayOutputStream();
        private int current, used;

        Bits put(long value, int bits) {
            for (int i = 0; i < bits; i++) {
                current |= (int) (value >>> i & 1) << used;
                if (++used == 8) {
                    out.write(current);
                    current = used = 0;
                }
            }
            return this;
        }

        Bits text(String s) {
            for (byte b : s.getBytes(StandardCharsets.UTF_8)) put(b, 8);
            return this;
        }

        byte[] bytes() {
            if (used > 0) put(0, 8 - used);
            return out.toByteArray();
        }
    }

    /** A code book. First everything that will be written is counted, then {@link #build} gives frequent entries short codes. */
    private static final class Book {
        final int dim, entries, peak;
        final int[] count, length;
        final int[] code;

        /** @param peak largest value of a residue book, or 0 for one that codes plain numbers */
        Book(int dim, int entries, int peak) {
            this.dim = dim;
            this.entries = entries;
            this.peak = peak;
            count = new int[entries];
            length = new int[entries];
            code = new int[entries];
            // A book with fewer than two entries in use has no valid tree.
            count[0] = count[1] = 1;
        }

        /** Huffman's lengths, then the codes in the order in which the decoder hands them out: section 3.2.1. */
        void build() {
            record Node(int weight, int id, Node left, Node right) {}
            PriorityQueue<Node> queue = new PriorityQueue<>((a, b) -> a.weight != b.weight ? Integer.compare(a.weight, b.weight) : Integer.compare(a.id, b.id));
            for (int i = 0; i < entries; i++) if (count[i] > 0) queue.add(new Node(count[i], i, null, null));
            int next = entries;
            while (queue.size() > 1) {
                Node a = queue.poll(), b = queue.poll();
                queue.add(new Node(a.weight + b.weight, next++, a, b));
            }
            List<Node> level = List.of(queue.poll());
            for (int depth = 0; !level.isEmpty(); depth++) {
                List<Node> below = new ArrayList<>();
                for (Node n : level) {
                    if (n.left == null) length[n.id] = depth;
                    else below.addAll(List.of(n.left, n.right));
                }
                level = below;
            }
            // free[n] is the lowest free branch of length n, with its bits at the top.
            int[] free = new int[33];
            boolean first = true;
            for (int i = 0; i < entries; i++) {
                int bits = length[i], at = bits;
                if (bits == 0) continue;
                if (first) {
                    for (int n = 1; n <= bits; n++) free[n] = 1 << 32 - n;
                    first = false;
                    continue;
                }
                while (free[at] == 0) at--;
                code[i] = free[at];
                free[at] = 0;
                for (int n = bits; n > at; n--) free[n] = code[i] + (1 << 32 - n);
            }
        }

        void write(Bits out, int entry) {
            for (int i = 0; i < length[entry]; i++) out.put(code[entry] >>> 31 - i, 1);
        }

        void header(Bits out) {
            out.put(0x564342, 24).put(dim, 16).put(entries, 24).put(0, 1).put(1, 1);
            for (int n : length) {
                out.put(n > 0 ? 1 : 0, 1);
                if (n > 0) out.put(n - 1, 5);
            }
            out.put(peak > 0 ? 1 : 0, 4);
            if (peak == 0) return;
            // Values from -peak in steps of 1. The two numbers are floats of section 9.2.2, whose exponent 788 means 1.
            int values = 2 * peak + 1, bits = width(values - 1);
            out.put(1L << 31 | 788L << 21 | peak, 32).put(788L << 21 | 1, 32).put(bits - 1, 4).put(0, 1);
            for (int i = 0; i < values; i++) out.put(i, bits);
        }
    }

    /** What one block says, before it is written. */
    private record Block(int[] ends, int[] corners, int[] classes, int[] entries) {}

    private final int rate;
    private final double quality;
    private final Book corners = new Book(1, 2 * RANGE, 0);
    private final Book classWords = new Book(PER_WORD, (int) Math.pow(CLASSES, PER_WORD), 0);
    private final Book[] values = new Book[CLASSES];

    private Vorbis(int rate, double quality) {
        this.rate = rate;
        this.quality = quality;
        for (int c = 1; c < CLASSES; c++) values[c] = new Book(DIM[c], (int) Math.pow(2 * PEAK[c] + 1, DIM[c]), PEAK[c]);
    }

    /** @param quality decibels between the sound and the size of a coding step at the lowest frequencies; it gets less higher up. The noise itself is 11 lower */
    static byte[] encode(float[] sound, int rate, double quality) {
        return new Vorbis(rate, quality).run(sound);
    }

    private byte[] run(float[] sound) {
        int blocks = (sound.length + HALF - 1) / HALF + 1;
        List<Block> coded = new ArrayList<>();
        for (int b = 0; b < blocks; b++) coded.add(code(spectrum(sound, (b - 1) * HALF)));
        corners.build();
        classWords.build();
        for (int c = 1; c < CLASSES; c++) values[c].build();

        // The serial number only tells streams in one file apart, so it can be fixed. That keeps the files the same on every run.
        Pages pages = new Pages(1);
        pages.packet(identification(), 0, true);
        pages.packet(new Bits().put(3, 8).text("vorbis").put(11, 32).text("Spellbeasts").put(0, 32).put(1, 1).bytes(), 0, false);
        pages.packet(setup(), 0, true);
        // The first block only fills the overlap. After the last one the count is the length of the sound, which cuts off the rest.
        for (int b = 0; b < blocks; b++) pages.packet(audio(coded.get(b)), Math.min(b * HALF, sound.length), b == blocks - 1);
        return pages.out.toByteArray();
    }

    /** The lapped transform of section 4.3.6, turned round. Two overlapping blocks add up to the sound again. */
    private static double[] spectrum(float[] sound, int from) {
        double[] in = new double[BLOCK], out = new double[HALF];
        for (int i = 0; i < BLOCK; i++) if (from + i >= 0 && from + i < sound.length) in[i] = WINDOW[i] * sound[from + i];
        for (int k = 0; k < HALF; k++) {
            double sum = 0;
            // The angle (2i + 1 + N/2)(2k + 1) * pi / 2N, in steps of the table.
            int angle = (1 + HALF) * (2 * k + 1), step = 2 * (2 * k + 1);
            for (int i = 0; i < BLOCK; i++, angle += step) sum += in[i] * COSINES[angle & 4 * BLOCK - 1];
            out[k] = sum * 4 / BLOCK;
        }
        return out;
    }

    private Block code(double[] spectrum) {
        int[] target = floor(spectrum);
        if (target == null) return new Block(null, null, null, null);
        int[] coded = new int[POSTS.length], y = new int[POSTS.length];
        boolean[] used = new boolean[POSTS.length];
        used[0] = used[1] = true;
        y[0] = target[0];
        y[1] = target[1];
        for (int i = 2; i < POSTS.length; i++) corner(i, target, y, coded, used);
        double[] curve = curve(y, used);

        int[] q = new int[HALF], classes = new int[PARTITIONS], entries = new int[HALF];
        for (int k = 0; k < TOP; k++) q[k] = Math.clamp(Math.round(spectrum[k] / curve[k]), -127, 127);
        for (int p = 0; p < PARTITIONS; p++) {
            int peak = 0;
            for (int k = p * PARTITION; k < (p + 1) * PARTITION; k++) peak = Math.max(peak, Math.abs(q[k]));
            while (PEAK[classes[p]] < peak) classes[p]++;
            int c = classes[p];
            if (c == 0) continue;
            for (int k = p * PARTITION; k < (p + 1) * PARTITION; k += DIM[c]) {
                for (int d = DIM[c] - 1; d >= 0; d--) entries[k] = entries[k] * (2 * PEAK[c] + 1) + q[k + d] + PEAK[c];
                values[c].count[entries[k]]++;
            }
        }
        for (int p = 0; p < PARTITIONS; p += PER_WORD) classWords.count[word(classes, p)]++;
        for (int i = 2; i < POSTS.length; i++) corners.count[coded[i]]++;
        return new Block(new int[] {y[0], y[1]}, coded, classes, entries);
    }

    private static int word(int[] classes, int p) {
        int word = 0;
        for (int i = 0; i < PER_WORD; i++) word = word * CLASSES + classes[p + i];
        return word;
    }

    /** How coarse each corner's surroundings may be coded, as heights on the floor, or null for silence. */
    private int[] floor(double[] spectrum) {
        int[] heights = new int[POSTS.length];
        boolean silent = true;
        for (int i = 0; i < POSTS.length; i++) {
            int x = POSTS[i], low = below(i, POSTS.length), high = above(i, POSTS.length);
            int from = x == 0 ? 0 : (POSTS[low] + x) / 2, to = x == HALF ? HALF : (x + POSTS[high] + 1) / 2;
            double energy = 0;
            for (int k = from; k < to; k++) energy += spectrum[k] * spectrum[k];
            double level = 10 * Math.log10(energy / (to - from) + 1e-12);
            // Noise next to a loud sound is masked. Up high the ear asks for less, and below -68 dB nobody hears it in a game.
            double noise = Math.max(level - quality * (1 - 0.9 * Math.sqrt(x / (double) HALF)), -68);
            if (level > -80) silent = false;
            heights[i] = Math.clamp(Math.round((noise / 0.5469 + 255) / MULTIPLIER), 1, RANGE - 1);
        }
        return silent ? null : heights;
    }

    /** The nearest corner to the left among the first {@code count}. */
    private static int below(int i, int count) {
        int best = 0;
        for (int j = 0; j < count; j++) if (POSTS[j] < POSTS[i] && POSTS[j] > POSTS[best]) best = j;
        return best;
    }

    private static int above(int i, int count) {
        int best = 1;
        for (int j = 0; j < count; j++) if (POSTS[j] > POSTS[i] && POSTS[j] < POSTS[best]) best = j;
        return best;
    }

    /** Codes a corner as its distance from the line between its neighbours: section 7.2.4, step 1, turned round. */
    private static void corner(int i, int[] target, int[] y, int[] coded, boolean[] used) {
        int low = below(i, i), high = above(i, i);
        int dy = y[high] - y[low], off = Math.abs(dy) * (POSTS[i] - POSTS[low]) / (POSTS[high] - POSTS[low]);
        int expected = dy < 0 ? y[low] - off : y[low] + off, up = RANGE - expected, room = Math.min(up, expected), d = target[i] - expected;
        y[i] = target[i];
        if (d == 0) return;
        used[i] = used[low] = used[high] = true;
        if (d > 0) coded[i] = d < room ? 2 * d : d + expected;
        else coded[i] = -d <= room ? -2 * d - 1 : -d + up - 1;
    }

    /** Draws the floor as the decoder does, in whole steps from corner to corner: section 9.2.7. */
    private static double[] curve(int[] y, boolean[] used) {
        double[] curve = new double[HALF];
        Integer[] order = new Integer[POSTS.length];
        for (int i = 0; i < order.length; i++) order[i] = i;
        Arrays.sort(order, (a, b) -> Integer.compare(POSTS[a], POSTS[b]));
        int x0 = 0, y0 = y[0] * MULTIPLIER;
        for (int i : order) {
            if (!used[i] || i == 0) continue;
            int x1 = POSTS[i], y1 = y[i] * MULTIPLIER, dy = y1 - y0, dx = x1 - x0, base = dy / dx, rest = Math.abs(dy) - Math.abs(base) * dx;
            for (int x = x0, at = y0, error = 0; x < x1; x++) {
                curve[x] = DECIBELS[at];
                at += base;
                error += rest;
                if (error >= dx) {
                    error -= dx;
                    at += dy < 0 ? -1 : 1;
                }
            }
            x0 = x1;
            y0 = y1;
        }
        return curve;
    }

    private byte[] audio(Block block) {
        Bits out = new Bits().put(0, 1);
        if (block.ends == null) return out.put(0, 1).bytes();
        out.put(1, 1).put(block.ends[0], width(RANGE - 1)).put(block.ends[1], width(RANGE - 1));
        for (int i = 2; i < POSTS.length; i++) corners.write(out, block.corners[i]);
        for (int p = 0; p < PARTITIONS; p++) {
            if (p % PER_WORD == 0) classWords.write(out, word(block.classes, p));
            int c = block.classes[p];
            if (c > 0) for (int k = p * PARTITION; k < (p + 1) * PARTITION; k += DIM[c]) values[c].write(out, block.entries[k]);
        }
        return out.bytes();
    }

    private byte[] identification() {
        int size = width(BLOCK - 1);
        return new Bits().put(1, 8).text("vorbis").put(0, 32).put(1, 8).put(rate, 32).put(0, 32).put(0, 32).put(0, 32)
            .put(size, 4).put(size, 4).put(1, 1).bytes();
    }

    /** Section 4.2.4. */
    private byte[] setup() {
        Bits out = new Bits().put(5, 8).text("vorbis").put(CLASSES, 8);
        corners.header(out);
        classWords.header(out);
        for (int c = 1; c < CLASSES; c++) values[c].header(out);
        out.put(0, 6).put(0, 16);
        // One floor of type 1. All its partitions are of one class, which reads each corner with book 0.
        int parts = (POSTS.length - 2) / FLOOR_CLASS_DIM;
        out.put(0, 6).put(1, 16).put(parts, 5);
        for (int i = 0; i < parts; i++) out.put(0, 4);
        out.put(FLOOR_CLASS_DIM - 1, 3).put(0, 2).put(1, 8).put(MULTIPLIER - 1, 2).put(width(HALF - 1), 4);
        for (int i = 2; i < POSTS.length; i++) out.put(POSTS[i], width(HALF - 1));
        // One residue of type 1, whose class words are book 1. Each class but the first has one book, in its first pass.
        out.put(0, 6).put(1, 16).put(0, 24).put(HALF, 24).put(PARTITION - 1, 24).put(CLASSES - 1, 6).put(1, 8);
        for (int c = 0; c < CLASSES; c++) out.put(c > 0 ? 1 : 0, 3).put(0, 1);
        for (int c = 1; c < CLASSES; c++) out.put(1 + c, 8);
        // One mapping without coupling, and one mode.
        out.put(0, 6).put(0, 16).put(0, 1).put(0, 1).put(0, 2).put(0, 8).put(0, 8).put(0, 8);
        return out.put(0, 6).put(0, 1).put(0, 16).put(0, 16).put(0, 8).put(1, 1).bytes();
    }

    /** Bits needed for a number. */
    private static int width(int n) {
        return 32 - Integer.numberOfLeadingZeros(n);
    }

    /** The OGG container: packets cut into pages with a checksum each. */
    private static final class Pages {
        final ByteArrayOutputStream out = new ByteArrayOutputStream();
        private final ByteArrayOutputStream body = new ByteArrayOutputStream(), lacing = new ByteArrayOutputStream();
        private final int serial;
        private int number;
        private long position;

        Pages(int serial) {
            this.serial = serial;
        }

        /**
         * @param end samples that are complete after this packet
         * @param flush ends the page: after the first header, before the sound, and at the very end
         */
        void packet(byte[] data, long end, boolean flush) {
            if (lacing.size() + data.length / 255 + 1 > 255) page(false);
            for (int left = data.length; left >= 0; left -= 255) lacing.write(Math.min(left, 255));
            body.writeBytes(data);
            position = end;
            if (flush) page(end > 0);
        }

        private void page(boolean last) {
            Bits page = new Bits().text("OggS").put(0, 8).put((number == 0 ? 2 : 0) | (last ? 4 : 0), 8)
                .put(position, 64).put(serial, 32).put(number++, 32).put(0, 32).put(lacing.size(), 8);
            for (byte b : lacing.toByteArray()) page.put(b, 8);
            for (byte b : body.toByteArray()) page.put(b, 8);
            byte[] bytes = page.bytes();
            int sum = 0;
            for (byte b : bytes) {
                sum ^= b << 24;
                for (int i = 0; i < 8; i++) sum = sum << 1 ^ (sum < 0 ? 0x04C11DB7 : 0);
            }
            for (int i = 0; i < 4; i++) bytes[22 + i] = (byte) (sum >>> 8 * i);
            out.writeBytes(bytes);
            body.reset();
            lacing.reset();
        }
    }
}

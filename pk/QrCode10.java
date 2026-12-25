import java.awt.image.BufferedImage;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Локальный QR-кодогенератор: QR Model 2, версия 10, коррекция ошибок L.
 * Внешние библиотеки и подключение к Интернету не требуются.
 */
final class QrCode10 {
    private static final int VERSION = 10;
    private static final int SIZE = 17 + 4 * VERSION;
    private static final int DATA_CODEWORDS = 274;
    private static final int ECC_PER_BLOCK = 18;
    private static final int[] BLOCK_DATA_LENGTHS = {68, 68, 69, 69};

    private QrCode10() { }

    static BufferedImage createImage(String text, int scale, int border) {
        byte[] data = text.getBytes(StandardCharsets.UTF_8);
        if (data.length > 271) {
            throw new IllegalArgumentException(
                    "Данные одного куска слишком длинные для QR-кода версии 10-L (максимум 271 байт). " +
                    "Сократите текст записи или имя сотрудника.");
        }
        if (scale < 1 || border < 4) {
            throw new IllegalArgumentException("Некорректный размер QR-кода.");
        }

        int[] codewords = makeCodewords(data);
        int[][] modules = new int[SIZE][SIZE];
        boolean[][] function = new boolean[SIZE][SIZE];
        for (int r = 0; r < SIZE; r++) {
            for (int c = 0; c < SIZE; c++) modules[r][c] = -1;
        }

        setupFinder(modules, function, 0, 0);
        setupFinder(modules, function, SIZE - 7, 0);
        setupFinder(modules, function, 0, SIZE - 7);
        setupAlignment(modules, function);
        setupTiming(modules, function);
        setupFormatInfo(modules, function, 0); // Маска 0, уровень коррекции L.
        setupVersionInfo(modules, function);
        mapData(modules, function, codewords, 0);

        int fullSize = (SIZE + border * 2) * scale;
        BufferedImage image = new BufferedImage(fullSize, fullSize, BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < fullSize; y++) {
            for (int x = 0; x < fullSize; x++) image.setRGB(x, y, 0xFFFFFFFF);
        }
        for (int r = 0; r < SIZE; r++) {
            for (int c = 0; c < SIZE; c++) {
                if (modules[r][c] == 1) {
                    int x0 = (c + border) * scale;
                    int y0 = (r + border) * scale;
                    for (int dy = 0; dy < scale; dy++) {
                        for (int dx = 0; dx < scale; dx++) image.setRGB(x0 + dx, y0 + dy, 0xFF000000);
                    }
                }
            }
        }
        return image;
    }

    private static int[] makeCodewords(byte[] data) {
        List<Integer> bits = new ArrayList<>();
        putBits(bits, 0x4, 4);            // Режим Byte.
        putBits(bits, data.length, 16);  // Для версии 10 длина занимает 16 бит.
        for (byte value : data) putBits(bits, value & 0xFF, 8);

        int capacityBits = DATA_CODEWORDS * 8;
        for (int i = 0; i < Math.min(4, capacityBits - bits.size()); i++) bits.add(0);
        while (bits.size() % 8 != 0) bits.add(0);

        int[] dataWords = new int[DATA_CODEWORDS];
        for (int i = 0; i < bits.size() / 8; i++) {
            int value = 0;
            for (int j = 0; j < 8; j++) value = (value << 1) | bits.get(i * 8 + j);
            dataWords[i] = value;
        }
        int filled = bits.size() / 8;
        int pad = 0;
        while (filled < DATA_CODEWORDS) {
            dataWords[filled++] = (pad++ % 2 == 0) ? 0xEC : 0x11;
        }

        int[][] dataBlocks = new int[BLOCK_DATA_LENGTHS.length][];
        int[][] eccBlocks = new int[BLOCK_DATA_LENGTHS.length][];
        int offset = 0;
        for (int block = 0; block < BLOCK_DATA_LENGTHS.length; block++) {
            int count = BLOCK_DATA_LENGTHS[block];
            dataBlocks[block] = new int[count];
            System.arraycopy(dataWords, offset, dataBlocks[block], 0, count);
            offset += count;
            eccBlocks[block] = reedSolomonRemainder(dataBlocks[block], ECC_PER_BLOCK);
        }

        int[] result = new int[346];
        int out = 0;
        int maxData = 69;
        for (int i = 0; i < maxData; i++) {
            for (int block = 0; block < dataBlocks.length; block++) {
                if (i < dataBlocks[block].length) result[out++] = dataBlocks[block][i];
            }
        }
        for (int i = 0; i < ECC_PER_BLOCK; i++) {
            for (int block = 0; block < eccBlocks.length; block++) result[out++] = eccBlocks[block][i];
        }
        if (out != result.length) throw new IllegalStateException("Ошибка формирования QR-кода.");
        return result;
    }

    private static void putBits(List<Integer> target, int value, int count) {
        for (int i = count - 1; i >= 0; i--) target.add((value >>> i) & 1);
    }

    private static int[] reedSolomonRemainder(int[] data, int degree) {
        int[] generator = {1};
        int root = 1;
        for (int i = 0; i < degree; i++) {
            int[] next = new int[generator.length + 1];
            for (int j = 0; j < generator.length; j++) {
                next[j] ^= generator[j];
                next[j + 1] ^= gfMultiply(generator[j], root);
            }
            generator = next;
            root = gfMultiply(root, 2);
        }

        int[] remainder = new int[data.length + degree];
        System.arraycopy(data, 0, remainder, 0, data.length);
        for (int i = 0; i < data.length; i++) {
            int factor = remainder[i];
            if (factor != 0) {
                for (int j = 0; j < generator.length; j++) {
                    remainder[i + j] ^= gfMultiply(generator[j], factor);
                }
            }
        }
        int[] result = new int[degree];
        System.arraycopy(remainder, data.length, result, 0, degree);
        return result;
    }

    private static int gfMultiply(int x, int y) {
        int z = 0;
        for (int i = 7; i >= 0; i--) {
            z = (z << 1) ^ (((z >>> 7) & 1) * 0x11D);
            z ^= ((y >>> i) & 1) * x;
        }
        return z & 0xFF;
    }

    private static void setupFinder(int[][] m, boolean[][] f, int top, int left) {
        for (int r = -1; r <= 7; r++) {
            for (int c = -1; c <= 7; c++) {
                int y = top + r, x = left + c;
                if (y < 0 || y >= SIZE || x < 0 || x >= SIZE) continue;
                boolean dark = r >= 0 && r <= 6 && c >= 0 && c <= 6
                        && (r == 0 || r == 6 || c == 0 || c == 6
                        || (r >= 2 && r <= 4 && c >= 2 && c <= 4));
                m[y][x] = dark ? 1 : 0;
                f[y][x] = true;
            }
        }
    }

    private static void setupAlignment(int[][] m, boolean[][] f) {
        int[] positions = {6, 28, 50};
        for (int cy : positions) {
            for (int cx : positions) {
                if (f[cy][cx]) continue;
                for (int dy = -2; dy <= 2; dy++) {
                    for (int dx = -2; dx <= 2; dx++) {
                        boolean dark = Math.abs(dy) == 2 || Math.abs(dx) == 2 || (dy == 0 && dx == 0);
                        m[cy + dy][cx + dx] = dark ? 1 : 0;
                        f[cy + dy][cx + dx] = true;
                    }
                }
            }
        }
    }

    private static void setupTiming(int[][] m, boolean[][] f) {
        for (int i = 8; i < SIZE - 8; i++) {
            if (!f[i][6]) {
                m[i][6] = (i % 2 == 0) ? 1 : 0;
                f[i][6] = true;
            }
            if (!f[6][i]) {
                m[6][i] = (i % 2 == 0) ? 1 : 0;
                f[6][i] = true;
            }
        }
    }

    private static void setupFormatInfo(int[][] m, boolean[][] f, int mask) {
        int data = (1 << 3) | mask; // Уровень L кодируется значением 01.
        int rem = data << 10;
        while (bitLength(rem) - bitLength(0x537) >= 0) {
            rem ^= 0x537 << (bitLength(rem) - bitLength(0x537));
        }
        int bits = ((data << 10) | rem) ^ 0x5412;

        for (int i = 0; i < 15; i++) {
            int bit = ((bits >>> i) & 1);
            int y;
            if (i < 6) y = i;
            else if (i < 8) y = i + 1;
            else y = SIZE - 15 + i;
            m[y][8] = bit;
            f[y][8] = true;

            int x;
            if (i < 8) x = SIZE - i - 1;
            else if (i == 8) x = 7;
            else x = 15 - i - 1;
            m[8][x] = bit;
            f[8][x] = true;
        }
        m[SIZE - 8][8] = 1;
        f[SIZE - 8][8] = true;
    }

    private static void setupVersionInfo(int[][] m, boolean[][] f) {
        int version = VERSION;
        int rem = version << 12;
        while (bitLength(rem) - bitLength(0x1F25) >= 0) {
            rem ^= 0x1F25 << (bitLength(rem) - bitLength(0x1F25));
        }
        int bits = (version << 12) | rem;
        for (int i = 0; i < 18; i++) {
            int bit = (bits >>> i) & 1;
            int a = i / 3;
            int b = i % 3 + SIZE - 11;
            m[a][b] = bit;
            m[b][a] = bit;
            f[a][b] = true;
            f[b][a] = true;
        }
    }

    private static int bitLength(int value) {
        return value == 0 ? 0 : 32 - Integer.numberOfLeadingZeros(value);
    }

    private static void mapData(int[][] m, boolean[][] f, int[] data, int mask) {
        int bitIndex = 0;
        int row = SIZE - 1;
        int direction = -1;
        for (int right = SIZE - 1; right >= 1; right -= 2) {
            if (right == 6) right--;
            while (true) {
                for (int offset = 0; offset < 2; offset++) {
                    int col = right - offset;
                    if (!f[row][col]) {
                        int dark = 0;
                        if (bitIndex < data.length * 8) {
                            dark = (data[bitIndex >>> 3] >>> (7 - (bitIndex & 7))) & 1;
                        }
                        if (mask == 0 && ((row + col) % 2 == 0)) dark ^= 1;
                        m[row][col] = dark;
                        bitIndex++;
                    }
                }
                row += direction;
                if (row < 0 || row >= SIZE) {
                    row -= direction;
                    direction = -direction;
                    break;
                }
            }
        }
        if (bitIndex < data.length * 8) {
            throw new IllegalStateException("Не все данные QR-кода были размещены.");
        }
    }
}

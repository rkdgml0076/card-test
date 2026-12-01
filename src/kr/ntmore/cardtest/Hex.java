package kr.ntmore.cardtest;

public final class Hex {
    private Hex() {
    }

    public static String format(byte[] data) {
        if (data == null) {
            return "";
        }
        StringBuilder out = new StringBuilder(data.length * 3);
        for (int i = 0; i < data.length; i++) {
            if (i > 0) {
                out.append(' ');
            }
            out.append(String.format("%02X", data[i] & 0xFF));
        }
        return out.toString();
    }

    public static String group4(String text) {
        if (text == null) {
            return "";
        }
        String compact = text.replace(" ", "").replace(":", "").replace("-", "").trim();
        StringBuilder out = new StringBuilder();
        int limit = Math.min(compact.length(), 16);
        for (int i = 0; i < limit; i++) {
            if (i > 0 && (i % 4) == 0) {
                out.append(' ');
            }
            out.append(Character.toUpperCase(compact.charAt(i)));
        }
        return out.toString();
    }

    public static byte[] parse(String text) {
        if (text == null) {
            return null;
        }
        String compact = text.replace(" ", "").replace(":", "").replace("-", "").trim();
        if (compact.length() == 0 || (compact.length() % 2) != 0) {
            return null;
        }
        byte[] out = new byte[compact.length() / 2];
        for (int i = 0; i < out.length; i++) {
            int hi = Character.digit(compact.charAt(i * 2), 16);
            int lo = Character.digit(compact.charAt(i * 2 + 1), 16);
            if (hi < 0 || lo < 0) {
                return null;
            }
            out[i] = (byte) ((hi << 4) | lo);
        }
        return out;
    }

    public static byte[] parse8(String text) {
        byte[] value = parse(text);
        if (value == null || value.length != 8) {
            return null;
        }
        return value;
    }

    public static boolean same(byte[] left, byte[] right) {
        if (left == null || right == null || left.length != right.length) {
            return false;
        }
        for (int i = 0; i < left.length; i++) {
            if (left[i] != right[i]) {
                return false;
            }
        }
        return true;
    }
}

package kr.ntmore.cardtest;

public final class CardProfile {
    public static final byte TYPE_P = 0x50;
    public static final byte ISSUER_CASHBEE = 0x0B;
    public static final byte ISSUER_TMONEY = 0x08;
    public static final byte[] TMONEY_AID = Hex.parse("D4100000030001");
    public static final byte[] CASHBEE_AID = Hex.parse("D4100000140001");

    private CardProfile() {
    }

    public static byte[] hostFrame(byte[] cardNumber) {
        byte[] frame = new byte[13];
        frame[0] = 0x02;
        frame[1] = 0x00;
        frame[2] = 0x09;
        frame[3] = (byte) CardStore.typeByte();
        System.arraycopy(cardNumber, 0, frame, 4, 8);
        int lrc = 0;
        for (int i = 1; i <= 11; i++) {
            lrc ^= frame[i] & 0xFF;
        }
        frame[12] = (byte) lrc;
        return frame;
    }
}

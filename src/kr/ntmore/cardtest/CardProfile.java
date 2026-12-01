package kr.ntmore.cardtest;

public final class CardProfile {
    public static final byte TYPE_P = 0x50; // type 50 하드 코딩 시도. 응답과 예상 줄은 이 값을 쓰지 않는다.
    public static final byte ISSUER_CASHBEE = 0x0B; // 43 캐시비 발행사 하드 코딩
    public static final byte ISSUER_TMONEY = 0x08; // 54 티머니 발행사 하드 코딩
    public static final byte[] TMONEY_AID = Hex.parse("D4100000030001"); // 54 티머니 AID 하드 코딩
    public static final byte[] CASHBEE_AID = Hex.parse("D4100000140001"); // 43 캐시비 AID 하드 코딩

    private CardProfile() {
    }

    public static byte[] hostFrame(byte[] cardNumber) {
        byte[] frame = new byte[13];
        frame[0] = 0x02;
        frame[1] = 0x00;
        frame[2] = 0x09;
        frame[3] = (byte) CardStore.typeByte(); // type 50 하드 코딩(TYPE_P)은 시도만 했고, 여기에는 넣지 않는다.
        System.arraycopy(cardNumber, 0, frame, 4, 8);
        int lrc = 0;
        for (int i = 1; i <= 11; i++) {
            lrc ^= frame[i] & 0xFF;
        }
        frame[12] = (byte) lrc;
        return frame;
    }
}

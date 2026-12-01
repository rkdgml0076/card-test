package kr.ntmore.cardtest;

import java.io.ByteArrayOutputStream;

public final class Responses {
    private static final byte[] CONFIG_AID = Hex.parse("A0000004520001");
    private static final byte[] TMONEY_AID = CardProfile.TMONEY_AID;
    private static final byte[] CASHBEE_AID = CardProfile.CASHBEE_AID;
    private static final byte[] FILE_4200 = new byte[] {0x42, 0x00};
    private static final byte[] OK = new byte[] {(byte) 0x90, 0x00};
    private static final byte[] NOT_SUPPORTED = new byte[] {0x6D, 0x00};
    private static final byte[] NOT_FOUND = new byte[] {0x6A, (byte) 0x82};

    private Responses() {
    }

    public static byte[] answer(byte[] apdu) {
        if (!CardStore.responding()) {
            return NOT_FOUND.clone();
        }
        if (apdu == null || apdu.length < 4) {
            return new byte[] {0x6F, 0x00};
        }
        int ins = apdu[1] & 0xFF;
        int p1 = apdu[2] & 0xFF;
        if (ins == 0xA4) {
            return select(p1, data(apdu));
        }
        if ((apdu[0] & 0xFF) == 0x90 && (ins == 0x4C || ins == 0x5C)) { // 54 티머니 90 4C, 43 캐시비 90 5C 하드 코딩
            return new byte[] {0x00, 0x00, 0x00, 0x00, (byte) 0x90, 0x00};
        }
        return NOT_SUPPORTED.clone();
    }

    private static byte[] select(int p1, byte[] data) {
        if (p1 == 0x04 && Hex.same(data, CONFIG_AID)) {
            return config();
        }
        if (p1 == 0x04 && Hex.same(data, CASHBEE_AID)) { // 43 캐시비 AID 하드 코딩
            return CardStore.cashbee() ? purse() : NOT_FOUND.clone();
        }
        if (p1 == 0x04 && Hex.same(data, TMONEY_AID)) { // 54 티머니 AID 하드 코딩
            return CardStore.cashbee() ? NOT_FOUND.clone() : purse();
        }
        if (p1 == 0x00 && Hex.same(data, FILE_4200)) {
            return purse();
        }
        if (p1 == 0x04) {
            return NOT_FOUND.clone();
        }
        return purse();
    }

    private static byte[] config() {
        byte[] body = concat(
                tlv(0x50, new byte[] {0x01, 0x00}),
                tlv(0x47, new byte[] {0x00, 0x07}),
                tlv(0x43, new byte[] {issuer()}), // 태그 0x43은 발행사 자리. MCU 타입 43이 아니다.
                tlv(0x11, balanceCommand()),
                tlv(0x4F, purseAid()),
                tlv(0x12, CardStore.number()),
                tlv(0x45, new byte[] {0x01}));
        byte[] fci = tlv(0x6F, concat(tlv(0x84, CONFIG_AID), tlv(0xA5, body)));
        return concat(fci, OK);
    }

    private static byte issuer() {
        return CardStore.cashbee() ? CardProfile.ISSUER_CASHBEE : CardProfile.ISSUER_TMONEY; // 43 캐시비 0B, 54 티머니 08 하드 코딩
    }

    private static byte[] purseAid() {
        return CardStore.cashbee() ? CASHBEE_AID : TMONEY_AID; // 43 캐시비 또는 54 티머니 AID 하드 코딩
    }

    private static byte[] balanceCommand() {
        byte ins = CardStore.cashbee() ? (byte) 0x5C : (byte) 0x4C; // 43 캐시비 5C, 54 티머니 4C 하드 코딩
        return new byte[] {(byte) 0x90, ins, 0x00, 0x00, 0x04};
    }

    private static byte[] purse() {
        byte[] info = new byte[47];
        info[0] = 0x00;
        info[1] = 0x10;
        info[2] = 0x01;
        info[3] = issuer();
        byte[] cardNumber = CardStore.number();
        System.arraycopy(cardNumber, 0, info, 4, 8);
        info[17] = 0x20;
        info[18] = 0x24;
        info[19] = 0x01;
        info[20] = 0x01;
        info[21] = 0x20;
        info[22] = (byte) 0x99;
        info[23] = 0x12;
        info[24] = 0x31;
        info[25] = 0x01;
        return concat(tlv(0x6F, tlv(0xB0, info)), OK);
    }

    private static byte[] data(byte[] apdu) {
        if (apdu.length < 5) {
            return new byte[0];
        }
        int lc = apdu[4] & 0xFF;
        if (apdu.length < 5 + lc) {
            return new byte[0];
        }
        byte[] out = new byte[lc];
        System.arraycopy(apdu, 5, out, 0, lc);
        return out;
    }

    private static byte[] tlv(int tag, byte[] value) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write(tag);
        out.write(value.length);
        out.write(value, 0, value.length);
        return out.toByteArray();
    }

    private static byte[] concat(byte[]... parts) {
        int size = 0;
        for (byte[] part : parts) {
            size += part.length;
        }
        byte[] out = new byte[size];
        int offset = 0;
        for (byte[] part : parts) {
            System.arraycopy(part, 0, out, offset, part.length);
            offset += part.length;
        }
        return out;
    }
}

package kr.ntmore.cardtest;

import android.nfc.Tag;
import android.nfc.tech.IsoDep;
import android.nfc.tech.NfcA;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public final class CardProbe {
    private static final String[][] KNOWN = new String[][] {
            {"CONFIG", "A0000004520001"},
            {"TMONEY", "D4100000030001"}, // 54 티머니 AID 하드 코딩
            {"CASHBEE", "D4100000140001"}, // 43 캐시비 AID 하드 코딩
            {"PPSE", "325041592E5359532E4444463031"}
    };

    private CardProbe() {
    }

    public static List<String> read(Tag tag) {
        ArrayList<String> lines = new ArrayList<String>();
        byte[] id = tag.getId();
        lines.add("CARD UID " + (id == null ? "" : Hex.format(id)));
        String[] techs = tag.getTechList();
        StringBuilder techText = new StringBuilder("CARD TECH");
        if (techs != null) {
            for (int i = 0; i < techs.length; i++) {
                String name = techs[i];
                int dot = name.lastIndexOf('.');
                techText.append(' ').append(dot >= 0 ? name.substring(dot + 1) : name);
            }
        }
        lines.add(techText.toString());

        NfcA nfcA = NfcA.get(tag);
        if (nfcA != null) {
            lines.add("CARD ATQA " + Hex.format(nfcA.getAtqa()));
            lines.add("CARD SAK " + String.format("%02X", nfcA.getSak() & 0xFF));
        }

        IsoDep iso = IsoDep.get(tag);
        if (iso == null) {
            lines.add("CARD ISO-DEP 없음. 공개 APDU 응답이 없습니다.");
            return lines;
        }
        try {
            iso.connect();
            iso.setTimeout(2000);
            ArrayList<String> seen = new ArrayList<String>();
            for (int i = 0; i < KNOWN.length; i++) {
                ask(iso, lines, seen, KNOWN[i][0], Hex.parse(KNOWN[i][1]));
            }
        } catch (IOException ex) {
            lines.add("CARD 연결 실패");
        } finally {
            try {
                iso.close();
            } catch (IOException ignored) {
            }
        }
        return lines;
    }

    private static void ask(IsoDep iso, List<String> lines, List<String> seen, String name, byte[] aid)
            throws IOException {
        if (aid == null) {
            return;
        }
        String key = Hex.format(aid);
        if (seen.contains(key)) {
            return;
        }
        seen.add(key);
        lines.add("CARD SELECT " + name + " " + key);
        byte[] response;
        try {
            response = select(iso, aid);
        } catch (IOException ex) {
            lines.add("CARD RX 실패");
            return;
        }
        lines.add("CARD RX " + Hex.format(response));
        byte[] next = findAid(response);
        if (next != null) {
            ask(iso, lines, seen, "NEXT", next);
        }
    }

    private static byte[] select(IsoDep iso, byte[] aid) throws IOException {
        byte[] withLe = new byte[aid.length + 6];
        withLe[0] = 0x00;
        withLe[1] = (byte) 0xA4;
        withLe[2] = 0x04;
        withLe[3] = 0x00;
        withLe[4] = (byte) aid.length;
        System.arraycopy(aid, 0, withLe, 5, aid.length);
        try {
            return iso.transceive(withLe);
        } catch (IOException first) {
            byte[] noLe = new byte[aid.length + 5];
            System.arraycopy(withLe, 0, noLe, 0, noLe.length);
            return iso.transceive(noLe);
        }
    }

    private static byte[] findAid(byte[] response) {
        if (response == null) {
            return null;
        }
        for (int i = 0; i + 2 < response.length; i++) {
            if ((response[i] & 0xFF) != 0x4F) {
                continue;
            }
            int length = response[i + 1] & 0xFF;
            if (length < 5 || length > 16 || i + 2 + length > response.length) {
                continue;
            }
            byte[] aid = new byte[length];
            System.arraycopy(response, i + 2, aid, 0, length);
            return aid;
        }
        return null;
    }
}

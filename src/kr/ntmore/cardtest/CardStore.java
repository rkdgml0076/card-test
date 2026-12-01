package kr.ntmore.cardtest;

import android.content.Context;
import android.content.SharedPreferences;

public final class CardStore {
    private static final String PREF = "card";
    private static final byte[] DEFAULT_NUMBER = new byte[] {
            0x10, 0x40, 0x12, (byte) 0x99, 0x17, 0x57, 0x25, 0x10
    };

    private static volatile byte[] number = DEFAULT_NUMBER.clone();
    private static volatile boolean responding = true;
    private static volatile int typeByte = 0x43; // 43 캐시비 하드 코딩. 기본값
    private static volatile int accountRole = Accounts.USER;

    private CardStore() {
    }

    public static void load(Context context) {
        SharedPreferences pref = context.getSharedPreferences(PREF, Context.MODE_PRIVATE);
        byte[] stored = Hex.parse8(pref.getString("number", ""));
        number = stored == null ? DEFAULT_NUMBER.clone() : stored;
        responding = pref.getBoolean("responding", true);
        int account = context.getSharedPreferences("auth", Context.MODE_PRIVATE).getInt("role", Accounts.NONE);
        if (account == Accounts.NONE) {
            account = context.getSharedPreferences("auth", Context.MODE_PRIVATE).getInt("lastRole", Accounts.USER);
        }
        accountRole = account;
        int storedType = pref.getInt(typeKey(account), 0x43); // 저장값이 없으면 43 캐시비 하드 코딩
        typeByte = storedType == 0x54 ? 0x54 : 0x43; // 54 티머니 또는 43 캐시비만 허용. 하드 코딩
    }

    public static int typeByte() {
        return typeByte;
    }

    public static boolean cashbee() {
        return typeByte == 0x43; // 43 캐시비 하드 코딩
    }

    public static void setType(Context context, int type) {
        typeByte = type == 0x54 ? 0x54 : 0x43; // 54 티머니, 그 외는 43 캐시비로 하드 코딩
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
                .edit()
                .putInt(typeKey(accountRole), typeByte)
                .commit();
    }

    private static String typeKey(int role) {
        return role == Accounts.ADMIN ? "typeByteAdmin" : "typeByteUser";
    }

    public static boolean responding() {
        return responding;
    }

    public static void setResponding(Context context, boolean enabled) {
        responding = enabled;
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
                .edit()
                .putBoolean("responding", enabled)
                .commit();
    }

    public static void save(Context context, byte[] cardNumber) {
        number = cardNumber.clone();
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
                .edit()
                .putString("type", "50") // type 50 하드 코딩 시도. 저장만 하고 읽지 않으며, 종류는 43 또는 54만 쓴다.
                .putString("number", Hex.format(number).replace(" ", ""))
                .commit();
    }

    public static byte[] number() {
        return number.clone();
    }
}

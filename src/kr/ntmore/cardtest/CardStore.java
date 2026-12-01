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
    private static volatile int typeByte = 0x43;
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
        int storedType = pref.getInt(typeKey(account), 0x43);
        typeByte = storedType == 0x54 ? 0x54 : 0x43;
    }

    public static int typeByte() {
        return typeByte;
    }

    public static boolean cashbee() {
        return typeByte == 0x43;
    }

    public static void setType(Context context, int type) {
        typeByte = type == 0x54 ? 0x54 : 0x43;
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
                .putString("type", "50")
                .putString("number", Hex.format(number).replace(" ", ""))
                .commit();
    }

    public static byte[] number() {
        return number.clone();
    }
}

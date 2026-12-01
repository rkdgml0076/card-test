package kr.ntmore.cardtest;

public final class Accounts {
    public static final int NONE = 0;
    public static final int USER = 1;
    public static final int ADMIN = 2;

    private Accounts() {
    }

    public static int role(String id, String password) {
        if (!"ntmore".equals(id)) {
            return NONE;
        }
        if ("ntmore09!@#".equals(password)) {
            return ADMIN;
        }
        if ("ntmore09".equals(password)) {
            return USER;
        }
        return NONE;
    }
}

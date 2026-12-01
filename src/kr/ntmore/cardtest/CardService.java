package kr.ntmore.cardtest;

import android.nfc.cardemulation.HostApduService;
import android.os.Bundle;

public class CardService extends HostApduService {
    @Override
    public void onCreate() {
        super.onCreate();
        CardStore.load(this);
    }

    @Override
    public byte[] processCommandApdu(byte[] commandApdu, Bundle extras) {
        byte[] response = Responses.answer(commandApdu);
        LogBus.add(this, "RX " + Hex.format(commandApdu));
        LogBus.add(this, "TX " + Hex.format(response));
        return response;
    }

    @Override
    public void onDeactivated(int reason) {
        LogBus.add(this, "링크 종료 " + reason);
    }
}

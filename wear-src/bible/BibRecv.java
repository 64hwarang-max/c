package __PKG__;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/* 성장일지 워치 앱이 보내는 오늘 자료 · 받은 기록 확인 */
public class BibRecv extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        WearStore.saveConf(c, i.getStringExtra("conf"));
        WearStore.ack(c, i.getStringExtra("ack"));
        BibMain m = BibMain.live;
        if (m != null) m.runOnUiThread(m::draw);
    }
}

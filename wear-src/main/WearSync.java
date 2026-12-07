package __PKG__;

import com.google.android.gms.wearable.DataEvent;
import com.google.android.gms.wearable.DataEventBuffer;
import com.google.android.gms.wearable.DataItem;
import com.google.android.gms.wearable.DataMapItem;
import com.google.android.gms.wearable.WearableListenerService;

public class WearSync extends WearableListenerService {
    @Override
    public void onDataChanged(DataEventBuffer events) {
        for (DataEvent e : events) {
            if (e.getType() != DataEvent.TYPE_CHANGED) continue;
            DataItem it = e.getDataItem();
            if (!"/gj/conf".equals(it.getUri().getPath())) continue;
            String js = DataMapItem.fromDataItem(it).getDataMap().getString("json");
            if (js != null) WearStore.saveConf(this, js);
        }
    }
}

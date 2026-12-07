package __PKG__;

import com.google.android.gms.wearable.DataEvent;
import com.google.android.gms.wearable.DataEventBuffer;
import com.google.android.gms.wearable.DataItem;
import com.google.android.gms.wearable.DataMapItem;
import com.google.android.gms.wearable.Wearable;
import com.google.android.gms.wearable.WearableListenerService;

public class WearLinkService extends WearableListenerService {
    @Override
    public void onDataChanged(DataEventBuffer events) {
        boolean any = false;
        for (DataEvent e : events) {
            if (e.getType() != DataEvent.TYPE_CHANGED) continue;
            DataItem it = e.getDataItem();
            String path = it.getUri().getPath();
            if (path == null || !path.startsWith("/gj/log")) continue;
            String js = DataMapItem.fromDataItem(it).getDataMap().getString("json");
            if (js != null) { WearLink.enqueue(this, js); any = true; }
            try { Wearable.getDataClient(this).deleteDataItems(it.getUri()); } catch (Exception x) { /* 무시 */ }
        }
        if (any) WearLink.ping();
    }
}

package cn.piaojia.book;

import android.content.*;
import android.app.*;
public class Undo extends BroadcastReceiver {
 public void onReceive(Context c,Intent i){
    String id=i.getStringExtra("id");if(id==null||Vault.has(c,"pin"))return;
    c.getSystemService(NotificationManager.class).cancel(id.hashCode());
    PendingResult result=goAsync();Book.io.execute(()->{try{Book.get(c).undo(id);}finally{result.finish();}});
 }
}


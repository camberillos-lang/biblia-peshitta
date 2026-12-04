package mx.bibliapeshitta.app;

import android.app.*;
import android.content.*;
import android.os.*;
import org.json.*;

public class AvisoReceiver extends BroadcastReceiver {
    static final String CHANNEL="biblia";
    static PendingIntent alarm(Context c,int id,String body,String route){
        Intent i=new Intent(c,AvisoReceiver.class).setAction("aviso-"+id);
        i.putExtra("id",id);i.putExtra("texto",body);i.putExtra("ruta",route);
        return PendingIntent.getBroadcast(c,id,i,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
    }
    static void detener(Context c){
        AlarmManager manager=c.getSystemService(AlarmManager.class);
        String old=c.getSharedPreferences("avisos",Context.MODE_PRIVATE).getString("ids","[]");
        try{
            JSONArray ids=new JSONArray(old);
            for(int i=0;i<ids.length();i++){
                int id=ids.optInt(i);
                Intent intent=new Intent(c,AvisoReceiver.class).setAction("aviso-"+id);
                PendingIntent pi=PendingIntent.getBroadcast(c,id,intent,PendingIntent.FLAG_NO_CREATE|PendingIntent.FLAG_IMMUTABLE);
                if(pi!=null){manager.cancel(pi);pi.cancel();}
            }
        }catch(Exception ignored){}
        c.getSharedPreferences("avisos",Context.MODE_PRIVATE).edit().remove("ids").apply();
    }
    static void programar(Context c,JSONArray list)throws JSONException{
        detener(c);
        AlarmManager manager=c.getSystemService(AlarmManager.class);
        JSONArray ids=new JSONArray();
        int limit=Math.min(list.length(),25);
        for(int i=0;i<limit;i++){
            JSONObject x=list.getJSONObject(i);
            long at=x.getLong("at");
            if(at<=System.currentTimeMillis())continue;
            int id=(x.getString("id")+"-"+i).hashCode()&0x7fffffff;
            String text=x.getString("cuerpo"),route=x.getString("ruta");
            PendingIntent pi=alarm(c,id,text,route);
            if(Build.VERSION.SDK_INT>=31 && !manager.canScheduleExactAlarms())
                manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,at,pi);
            else manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,at,pi);
            ids.put(id);
        }
        c.getSharedPreferences("avisos",Context.MODE_PRIVATE).edit().putString("ids",ids.toString()).apply();
    }
    static PendingIntent open(Context c,int id,String action,String route){
        Intent intent=new Intent(c,MainActivity.class);
        intent.setAction("peshitta."+action+"."+id);
        intent.putExtra("peshitta-action",action);
        intent.putExtra("peshitta-route",route);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
        return PendingIntent.getActivity(c,id+(action.equals("leido")?101:202),intent,
            PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
    }
    @Override public void onReceive(Context c,Intent incoming){
        int id=incoming.getIntExtra("id",0);
        String body=incoming.getStringExtra("texto");
        String route=incoming.getStringExtra("ruta");
        if(body==null||route==null)return;
        Notification.Builder b=new Notification.Builder(c,CHANNEL)
            .setSmallIcon(android.R.drawable.ic_menu_agenda)
            .setContentTitle("Biblia Peshitta")
            .setContentText(body.split("\\n")[0])
            .setStyle(new Notification.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setContentIntent(open(c,id,"abrir",route))
            .addAction(new Notification.Action.Builder(null,"LEÍDO",open(c,id,"leido",route)).build())
            .addAction(new Notification.Action.Builder(null,"VER CONTEXTO COMPLETO",open(c,id,"contexto",route)).build());
        NotificationManager manager=c.getSystemService(NotificationManager.class);
        try{manager.notify(id,b.build());}catch(SecurityException ignored){}
    }
}

package org.morpheflow.manager;

import android.content.Context;
import android.content.SharedPreferences;
import java.text.DateFormat;
import java.util.Date;

/** Stores verification metadata only, never an access credential. */
final class ConnectionState {
    private final SharedPreferences prefs;
    ConnectionState(Context context) {this(context,"github_connection_state");}
    ConnectionState(Context context,String file) {prefs=context.getSharedPreferences(file,Context.MODE_PRIVATE);}
    void record(String repository,boolean success) {
        prefs.edit().putString("repository",repository).putBoolean("success",success)
            .putLong("checked_at",System.currentTimeMillis()).commit();
    }
    void reset(){prefs.edit().clear().commit();}
    int state(String repository) {
        if(!repository.equals(prefs.getString("repository","")) || !prefs.contains("checked_at"))return 0;
        return prefs.getBoolean("success",false)?1:-1;
    }
    String label(String repository) {
        int state=state(repository);
        if(state==0)return "○ Acceso sin verificar";
        String date=DateFormat.getDateTimeInstance(DateFormat.SHORT,DateFormat.SHORT).format(new Date(prefs.getLong("checked_at",0)));
        return (state==1?"✓ Acceso verificado":"✕ Error de conexión")+"\nÚltima comprobación: "+date;
    }
    int color(String repository,boolean dark) {
        int state=state(repository);
        return state==1?(dark?0xFFAFE2B1:0xFF216B2C):state==-1?(dark?0xFFFFB4AB:0xFFB3261E):(dark?0xFFC8C8CC:0xFF62626A);
    }
}

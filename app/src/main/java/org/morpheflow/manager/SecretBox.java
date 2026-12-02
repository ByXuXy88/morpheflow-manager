package org.morpheflow.manager;

import android.util.Base64;
import com.goterl.lazysodium.SodiumAndroid;
final class SecretBox {
    private static final class Native {static final SodiumAndroid SODIUM=new SodiumAndroid();}
    static String encrypt(byte[] message,String publicKey) throws Exception {
        byte[] key=Base64.decode(publicKey,Base64.DEFAULT);
        if(key.length!=32||message==null||message.length>48000)throw new IllegalArgumentException("La clave pública de GitHub o el secreto no es válido.");
        byte[] encrypted=new byte[message.length+48];
        if(Native.SODIUM.sodium_init()<0||Native.SODIUM.crypto_box_seal(encrypted,message,message.length,key)!=0)throw new IllegalStateException("No se pudo cifrar la clave para GitHub.");
        return Base64.encodeToString(encrypted,Base64.NO_WRAP);
    }
}

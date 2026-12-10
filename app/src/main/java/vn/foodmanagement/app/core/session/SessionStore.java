package vn.foodmanagement.app.core.session;

import vn.foodmanagement.app.core.model.Models;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import com.google.gson.Gson;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

public final class SessionStore implements Credentials {
    private static final String ALIAS = "food.session.v1";
    private final SharedPreferences preferences;
    private final MutableLiveData<Boolean> signedIn = new MutableLiveData<>(false);
    private final Gson gson = new Gson();
    private Data data = new Data();
    private static class Data {
        String access, refresh, displayName, identifier, pushToken;
        boolean admin;
        long deviceId;
        long userId;
    }
    public SessionStore(Context context) {
        preferences = context.getSharedPreferences("session_vault", Context.MODE_PRIVATE);
        try {
            String value = preferences.getString("sealed", null);
            if(value != null) {
                String[] parts = value.split(":");
                Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
                cipher.init(Cipher.DECRYPT_MODE, key(), new GCMParameterSpec(128, Base64.decode(parts[0],Base64.NO_WRAP)));
                data = gson.fromJson(new String(cipher.doFinal(Base64.decode(parts[1],Base64.NO_WRAP)),StandardCharsets.UTF_8),Data.class);
            }
        } catch(Exception error) { preferences.edit().clear().apply(); data = new Data(); }
        notifySession(loggedIn());
    }
    private SecretKey key() throws Exception {
        KeyStore store = KeyStore.getInstance("AndroidKeyStore"); store.load(null);
        if(store.containsAlias(ALIAS)) return (SecretKey) store.getKey(ALIAS,null);
        KeyGenerator generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");
        generator.init(new KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build());
        return generator.generateKey();
    }
    private void persist() {
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding"); cipher.init(Cipher.ENCRYPT_MODE,key());
            String value = Base64.encodeToString(cipher.getIV(),Base64.NO_WRAP) + ":" + Base64.encodeToString(cipher.doFinal(gson.toJson(data).getBytes(StandardCharsets.UTF_8)),Base64.NO_WRAP);
            preferences.edit().putString("sealed",value).apply();
        } catch(Exception error) { throw new IllegalStateException("Không thể lưu phiên an toàn. Vui lòng thử đăng nhập lại.",error); }
    }
    @Override public synchronized String access() { return data.access; }
    public synchronized String accessFor(String owner) { return owner!=null&&owner.equals(data.refresh)?data.access:null; }
    @Override public synchronized String refresh() { return data.refresh; }
    public synchronized boolean loggedIn() { return data.access != null && !data.access.isEmpty() && data.refresh != null && !data.refresh.isEmpty(); }
    public synchronized boolean admin() { return data.admin; }
    public synchronized String name() { return data.displayName == null ? "Bạn" : data.displayName; }
    private void notifySession(boolean value){if(android.os.Looper.myLooper()==android.os.Looper.getMainLooper())signedIn.setValue(value);else signedIn.postValue(value);}
    public synchronized String identifier() { return data.identifier; }
    public synchronized long userId() { return data.userId; }
    public LiveData<Boolean> signedIn() { return signedIn; }
    public synchronized void login(Models.Auth auth,boolean admin) {
        if(auth == null || auth.accessToken == null || auth.accessToken.isEmpty() || auth.refreshToken == null || auth.refreshToken.isEmpty()) throw new IllegalArgumentException("Phản hồi đăng nhập thiếu token");
        Data next = new Data(); next.access=auth.accessToken; next.refresh=auth.refreshToken; next.admin=admin;
        next.pushToken=data.pushToken;
        if(auth.user!=null) { next.userId=auth.user.id;next.displayName=auth.user.fullName; next.identifier=auth.user.email!=null?auth.user.email:auth.user.phone; }
        Data previous=data;data=next;try{persist();}catch(RuntimeException failure){data=previous;throw failure;}notifySession(true);
    }
    @Override public synchronized boolean replaceAccess(String expected,String access) {
        if(expected==null || !expected.equals(data.refresh)) return false;
        data.access=access; persist(); return true;
    }
    @Override public synchronized void expireIf(String expected) { if(expected!=null && expected.equals(data.refresh)) clear(); }
    public synchronized void clear() { String push=data.pushToken; data=new Data(); data.pushToken=push; persist(); notifySession(false); }
    public synchronized String pushToken() { return data.pushToken; }
    public synchronized long deviceId() { return data.deviceId; }
    public synchronized void setPush(String token) { data.pushToken=token; persist(); }
    public synchronized void setDevice(long value) { data.deviceId=value; persist(); }
}

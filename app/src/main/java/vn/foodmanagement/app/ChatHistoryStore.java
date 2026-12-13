package vn.foodmanagement.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import com.google.gson.Gson;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.util.Arrays;
import java.util.List;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/** Encrypted, device-local history, isolated by backend and signed-in account. */
public final class ChatHistoryStore {
    private static final String ALIAS="food.chat.history.v1";
    private final SharedPreferences preferences;
    private final String scope;
    public ChatHistoryStore(Context context,long userId){
        if(userId<=0)throw new IllegalArgumentException("Missing chat account");
        preferences=context.getSharedPreferences("chat_history_v1",Context.MODE_PRIVATE);
        scope=BuildConfig.USER_URL+"#"+userId;
    }
    private SecretKey key()throws Exception{
        KeyStore store=KeyStore.getInstance("AndroidKeyStore");store.load(null);
        if(!store.containsAlias(ALIAS)){
            KeyGenerator generator=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");
            generator.init(new KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build());
            generator.generateKey();
        }
        return (SecretKey)store.getKey(ALIAS,null);
    }
    public List<AiChatModel.Message> load()throws Exception{
        String value=preferences.getString(scope,null);if(value==null)return new java.util.ArrayList<>();
        String[] parts=value.split(":");Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE,key(),new GCMParameterSpec(128,Base64.decode(parts[0],Base64.NO_WRAP)));
        cipher.updateAAD(scope.getBytes(StandardCharsets.UTF_8));
        AiChatModel.Message[] messages=new Gson().fromJson(new String(cipher.doFinal(Base64.decode(parts[1],Base64.NO_WRAP)),StandardCharsets.UTF_8),AiChatModel.Message[].class);
        return new java.util.ArrayList<>(Arrays.asList(messages));
    }
    public void save(List<AiChatModel.Message> messages)throws Exception{
        Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.ENCRYPT_MODE,key());
        cipher.updateAAD(scope.getBytes(StandardCharsets.UTF_8));
        String sealed=Base64.encodeToString(cipher.getIV(),Base64.NO_WRAP)+":"+Base64.encodeToString(cipher.doFinal(new Gson().toJson(messages).getBytes(StandardCharsets.UTF_8)),Base64.NO_WRAP);
        if(!preferences.edit().putString(scope,sealed).commit())throw new java.io.IOException("Không lưu được lịch sử");
    }
    public void clear()throws Exception{if(!preferences.edit().remove(scope).commit())throw new java.io.IOException("Không xóa được lịch sử");}
}

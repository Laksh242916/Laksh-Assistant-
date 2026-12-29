package in.laksh.jarvis;

import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/** App-private AES-GCM key generated in Android Keystore. No fallback to unencrypted writes. */
public final class LocalCrypto {
    private static final String ALIAS="jarvis_local_aes_v3";
    private static synchronized SecretKey key()throws Exception{
        KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);
        java.security.Key old=ks.getKey(ALIAS,null);if(old instanceof SecretKey)return (SecretKey)old;
        KeyGenerator gen=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");
        gen.init(new KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256).setRandomizedEncryptionRequired(true).build());
        return gen.generateKey();
    }
    public static String encrypt(String plaintext)throws Exception{
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.ENCRYPT_MODE,key());
        byte[] iv=c.getIV(),ciphertext=c.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));
        if(iv.length<12||iv.length>32)throw new IllegalStateException("Unexpected IV");
        byte[] combined=new byte[1+iv.length+ciphertext.length];combined[0]=(byte)iv.length;
        System.arraycopy(iv,0,combined,1,iv.length);System.arraycopy(ciphertext,0,combined,1+iv.length,ciphertext.length);
        return Base64.encodeToString(combined,Base64.NO_WRAP);
    }
    public static String decrypt(String ciphertext)throws Exception{
        byte[] data=Base64.decode(ciphertext,Base64.NO_WRAP);if(data.length<29)throw new IllegalArgumentException("Invalid ciphertext");
        int n=data[0]&255;if(n<12||n>32||data.length<=n+16)throw new IllegalArgumentException("Invalid ciphertext");
        byte[] iv=java.util.Arrays.copyOfRange(data,1,1+n);byte[] payload=java.util.Arrays.copyOfRange(data,1+n,data.length);
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.DECRYPT_MODE,key(),new GCMParameterSpec(128,iv));
        return new String(c.doFinal(payload),StandardCharsets.UTF_8);
    }
}

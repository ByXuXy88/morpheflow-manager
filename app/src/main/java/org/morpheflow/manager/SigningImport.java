package org.morpheflow.manager;

import java.io.*;
import java.security.*;
import java.util.*;
import android.util.Base64;

/** Only reads a document explicitly chosen by the user. No other app storage access. */
final class SigningImport implements AutoCloseable {
    byte[] store,password;final String certificate;
    private SigningImport(byte[] store,byte[] password,String certificate){this.store=store;this.password=password;this.certificate=certificate;}
    static SigningImport read(InputStream input,char[] suppliedPassword) throws Exception {
        byte[] bytes=null;char[] nextPassword=null;ByteArrayOutputStream output=new ByteArrayOutputStream();
        try{
            byte[] buffer=new byte[4096];int n;while((n=input.read(buffer))!=-1){if(output.size()+n>32768)throw new IllegalArgumentException("La clave supera el tamaño permitido. Exporta solo tu clave de Morphe (.p12).");output.write(buffer,0,n);}bytes=output.toByteArray();
            KeyStore source=KeyStore.getInstance("PKCS12");
            try{source.load(new ByteArrayInputStream(bytes),suppliedPassword);}catch(Exception platformFailure){
                // Older Android providers cannot read modern PBES2 PKCS12 files.
                // Use a provider instance only for this document; never replace global providers.
                try{source=KeyStore.getInstance("PKCS12",new org.bouncycastle.jce.provider.BouncyCastleProvider());source.load(new ByteArrayInputStream(bytes),suppliedPassword);}
                catch(Exception unsupported){throw new IllegalArgumentException("No se pudo abrir la clave. Revisa el archivo .p12 y su contraseña.");}
            }
            String alias=null;Enumeration<String> aliases=source.aliases();while(aliases.hasMoreElements()){String entry=aliases.nextElement();if(source.isKeyEntry(entry)){if(alias!=null)throw new IllegalArgumentException("El archivo contiene varias claves. Exporta únicamente la de Morphe.");alias=entry;}}
            if(alias==null)throw new IllegalArgumentException("El archivo no contiene una clave privada de firma.");
            Key key=source.getKey(alias,suppliedPassword);java.security.cert.Certificate[] chain=source.getCertificateChain(alias);
            if(!(key instanceof PrivateKey)||chain==null||chain.length==0)throw new IllegalArgumentException("La clave de firma no es válida.");
            Signature verifier=Signature.getInstance(key.getAlgorithm().equalsIgnoreCase("RSA")?"SHA256withRSA":"SHA256withECDSA");byte[] challenge=new byte[32];new SecureRandom().nextBytes(challenge);verifier.initSign((PrivateKey)key);verifier.update(challenge);byte[] proof=verifier.sign();verifier.initVerify(chain[0]);verifier.update(challenge);if(!verifier.verify(proof))throw new IllegalArgumentException("La clave y el certificado no corresponden.");
            String certificate=hex(MessageDigest.getInstance("SHA-256").digest(chain[0].getEncoded()));
            byte[] random=new byte[32];new SecureRandom().nextBytes(random);String generated=Base64.encodeToString(random,Base64.NO_WRAP);Arrays.fill(random,(byte)0);nextPassword=generated.toCharArray();
            KeyStore target=KeyStore.getInstance("PKCS12");target.load(null,nextPassword);target.setKeyEntry("morphe",key,nextPassword,chain);ByteArrayOutputStream packed=new ByteArrayOutputStream();target.store(packed,nextPassword);
            byte[] encoded=Base64.encode(packed.toByteArray(),Base64.NO_WRAP);if(encoded.length>48000)throw new IllegalArgumentException("La clave exportada supera el límite de GitHub.");
            return new SigningImport(encoded,generated.getBytes(java.nio.charset.StandardCharsets.UTF_8),certificate);
        }finally{if(bytes!=null)Arrays.fill(bytes,(byte)0);if(nextPassword!=null)Arrays.fill(nextPassword,'\0');Arrays.fill(suppliedPassword,'\0');}
    }
    static String hex(byte[] bytes){StringBuilder out=new StringBuilder();for(byte b:bytes)out.append(String.format(Locale.ROOT,"%02x",b&255));return out.toString();}
    public void close(){if(store!=null)Arrays.fill(store,(byte)0);if(password!=null)Arrays.fill(password,(byte)0);store=null;password=null;}
}

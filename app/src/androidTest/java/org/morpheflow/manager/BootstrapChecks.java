package org.morpheflow.manager;

import android.app.Instrumentation;
import android.util.Base64;
import org.json.*;
import java.util.*;
import java.io.*;
import java.security.*;
import java.nio.charset.StandardCharsets;
import com.goterl.lazysodium.SodiumAndroid;

final class BootstrapChecks {
    static final class Fake implements BootstrapService.Api {
        Map<String,String> files=new LinkedHashMap<>(),secrets=new LinkedHashMap<>();Map<String,String> staged;boolean privateRepo=true,initialized=true,conflict,failPassword;int writes,revision=1;String parent="head1",publicKey;final byte[] pk=new byte[32],sk=new byte[32];
        Fake(){SodiumAndroid sodium=new SodiumAndroid();if(sodium.sodium_init()<0||sodium.crypto_box_keypair(pk,sk)!=0)throw new AssertionError("synthetic sodium keypair");publicKey=Base64.encodeToString(pk,Base64.NO_WRAP);}
        public JSONObject call(String method,String suffix,JSONObject body) throws Exception {
            if(method.equals("GET")){
                if(suffix.isEmpty())return new JSONObject().put("private",privateRepo).put("default_branch","main");
                if(suffix.equals("/git/ref/heads/main")){if(!initialized)throw new GitHubClient.GitHubFailure(409,"empty");return new JSONObject().put("object",new JSONObject().put("sha",parent));}
                if(suffix.startsWith("/git/commits/"))return new JSONObject().put("tree",new JSONObject().put("sha","tree"));
                if(suffix.startsWith("/git/trees/")){JSONArray entries=new JSONArray();for(String path:files.keySet())entries.put(new JSONObject().put("path",path).put("type","blob"));return new JSONObject().put("sha","tree").put("tree",entries);}
                if(suffix.equals("/actions/secrets/public-key"))return new JSONObject().put("key_id","synthetic").put("key",publicKey);
                if(suffix.startsWith("/actions/secrets?")){JSONArray list=new JSONArray();for(String name:secrets.keySet())list.put(new JSONObject().put("name",name));return new JSONObject().put("total_count",secrets.size()).put("secrets",list);}
                if(suffix.startsWith("/contents/")){String path=suffix.substring(10);if(!files.containsKey(path))throw new GitHubClient.GitHubFailure(404,"absent");return new JSONObject().put("encoding","base64").put("content",Base64.encodeToString(files.get(path).getBytes(StandardCharsets.UTF_8),Base64.NO_WRAP)).put("sha",sha(files.get(path)));}
            }
            writes++;
            if(method.equals("PUT")&&suffix.startsWith("/contents/")){String path=suffix.substring(10);if(files.containsKey(path)&&!body.optString("sha").equals(sha(files.get(path))))throw new GitHubClient.GitHubFailure(409,"changed");files.put(path,new String(Base64.decode(body.getString("content"),Base64.DEFAULT),StandardCharsets.UTF_8));initialized=true;return new JSONObject();}
            if(method.equals("POST")&&suffix.equals("/git/trees")){if(!body.getString("base_tree").equals("tree"))throw new AssertionError("base tree");staged=new LinkedHashMap<>(files);JSONArray changes=body.getJSONArray("tree");for(int i=0;i<changes.length();i++){JSONObject item=changes.getJSONObject(i);staged.put(item.getString("path"),item.getString("content"));}return new JSONObject().put("sha","newtree");}
            if(method.equals("POST")&&suffix.equals("/git/commits")){if(!body.getJSONArray("parents").getString(0).equals(parent))throw new AssertionError("parent");return new JSONObject().put("sha","commit2");}
            if(method.equals("PATCH")){if(body.getBoolean("force"))throw new AssertionError("force prohibited");if(conflict)throw new GitHubClient.GitHubFailure(422,"divergent");files=staged;parent="head2";return new JSONObject();}
            if(method.equals("PUT")&&suffix.startsWith("/actions/secrets/")){String name=suffix.substring(suffix.lastIndexOf('/')+1);if(failPassword&&name.equals("KEYSTORE_PASSWORD")){failPassword=false;throw new GitHubClient.GitHubFailure(503,"synthetic interruption");}if(body.length()!=2||!body.getString("key_id").equals("synthetic"))throw new AssertionError("only encrypted secret value and key id");secrets.put(name,body.getString("encrypted_value"));return new JSONObject();}
            throw new AssertionError(method+" "+suffix);
        }
        String plaintext(String name) throws Exception {byte[] cipher=Base64.decode(secrets.get(name),Base64.DEFAULT),plain=new byte[cipher.length-48];if(new SodiumAndroid().crypto_box_seal_open(plain,cipher,cipher.length,pk,sk)!=0)throw new AssertionError("sealed box decrypt");return new String(plain,StandardCharsets.UTF_8);}
        static String sha(String value) throws Exception {return SigningImport.hex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));}
    }
    interface Action {void run() throws Exception;}
    static void reject(AutomationChecks.Check check,Action action,String name) throws Exception {boolean failed=false;try{action.run();}catch(IllegalArgumentException|GitHubClient.GitHubFailure e){failed=true;}check.test(failed,name);}
    static SigningImport fixture(Instrumentation runner) throws Exception {return SigningImport.read(runner.getContext().getAssets().open("synthetic-signing.p12"),"fixture-only".toCharArray());}
    static void run(Instrumentation runner,AutomationChecks.Check check) throws Exception {
        Map<String,String> template=BootstrapActivity.template(runner.getTargetContext());
        check.test(template.size()>=25&&template.get(".github/workflows/reddit.yml").contains("default: enabled")&&!template.get(".github/workflows/reddit.yml").contains("vars.AUTOMATION_ENABLED"),"clean starter schedules chosen apps without a hidden manual variable");
        check.test(template.keySet().stream().noneMatch(s->s.matches("profiles/.+\\.json")),"starter excludes per-user profile files");
        Fake publicRepo=new Fake();publicRepo.privateRepo=false;reject(check,()->new BootstrapService(publicRepo).prepare(template),"public repository rejected before writes");check.test(publicRepo.writes==0,"public setup performs no mutation");
        Fake project=new Fake();project.files.put("app/main.py","existing project");reject(check,()->new BootstrapService(project).prepare(template),"existing project cannot be overwritten");check.test(project.writes==0,"nonempty repository remains untouched");
        Fake repo=new Fake();repo.initialized=false;BootstrapService service=new BootstrapService(repo);check.test(service.inspect().contains("vacío")&&repo.writes==0,"empty repository can be checked without initialization");service.prepare(template);check.test(repo.files.containsKey("scripts/build.mjs")&&repo.files.containsKey("profiles/.gitkeep"),"empty repository receives complete engine in a single fast forward commit");int writes=repo.writes;service.prepare(template);check.test(repo.writes==writes,"preparing an existing compatible engine is idempotent");
        Fake preserved=new Fake();preserved.files.put("README.md","user content");new BootstrapService(preserved).prepare(template);check.test(preserved.files.get("README.md").equals("user content"),"user README is preserved");
        Fake race=new Fake();race.conflict=true;reject(check,()->new BootstrapService(race).prepare(template),"concurrent branch update is refused without force");check.test(!race.files.containsKey("scripts/build.mjs"),"failed atomic update leaves no partial engine files");
        reject(check,()->SigningImport.read(runner.getContext().getAssets().open("synthetic-signing.p12"),"incorrect".toCharArray()),"wrong signing password is rejected without uploading");
        java.security.Provider[] originalProviders=java.security.Security.getProviders();
        try(SigningImport key=fixture(runner)){
            check.test(key.certificate.matches("[0-9a-f]{64}"),"read public certificate of explicit synthetic PKCS12 fixture");
            // Read the modern fixture independently of the platform being tested.
            KeyStore before=KeyStore.getInstance("PKCS12",new org.bouncycastle.jce.provider.BouncyCastleProvider());try(InputStream input=runner.getContext().getAssets().open("synthetic-signing.p12")){before.load(input,"fixture-only".toCharArray());}
            service.signing(key,"this-device");check.test(new JSONObject(repo.files.get(".morpheflow/signing.json")).getString("status").equals("ready"),"signing ready is published only after both encrypted secrets");
            check.test(repo.secrets.size()==2&&!repo.secrets.get("KEYSTORE_BASE64").contains(new String(key.store,StandardCharsets.UTF_8)),"only sealed ciphertext is sent as GitHub secrets");
            KeyStore after=KeyStore.getInstance("PKCS12");char[] password=repo.plaintext("KEYSTORE_PASSWORD").toCharArray();after.load(new ByteArrayInputStream(Base64.decode(repo.plaintext("KEYSTORE_BASE64"),Base64.DEFAULT)),password);
            check.test(Arrays.equals(before.getKey("fixture","fixture-only".toCharArray()).getEncoded(),after.getKey("morphe",password).getEncoded())&&Arrays.equals(before.getCertificate("fixture").getEncoded(),after.getCertificate("morphe").getEncoded()),"decrypted cloud keystore keeps exact original private key and certificate with engine alias");
            reject(check,()->service.signing(key,"this-device"),"ready signing identity cannot be rotated by initial setup");
            Fake active=new Fake();active.files.putAll(template);active.files.put("profiles/example.json","{}");reject(check,()->new BootstrapService(active).signing(key,"this-device"),"existing app profiles block any signing replacement");check.test(active.writes==0,"existing signing setup receives no writes");
            Fake existingSecret=new Fake();existingSecret.files.putAll(template);existingSecret.secrets.put("KEYSTORE_BASE64","preexisting");reject(check,()->new BootstrapService(existingSecret).signing(key,"this-device"),"existing secret without setup marker is never overwritten");check.test(existingSecret.writes==0,"unmarked existing key remains untouched");
            Fake interrupted=new Fake();interrupted.files.putAll(template);interrupted.failPassword=true;BootstrapService partial=new BootstrapService(interrupted);reject(check,()->partial.signing(key,"this-device"),"interrupted secret upload reports failure");check.test(new JSONObject(interrupted.files.get(".morpheflow/signing.json")).getString("status").equals("pending"),"partial secret pair is never reported ready");reject(check,()->partial.signing(key,"another-device"),"other device cannot take over a reserved signing setup");partial.signing(key,"this-device");check.test(new JSONObject(interrupted.files.get(".morpheflow/signing.json")).getString("status").equals("ready"),"same device can safely retry a partial upload");
            // Synthetic interoperability material only, to cross-check with independent Python PyNaCl.
            JSONObject evidence=new JSONObject().put("secretKey",Base64.encodeToString(repo.sk,Base64.NO_WRAP)).put("publicKey",repo.publicKey).put("ciphertext",repo.secrets.get("KEYSTORE_PASSWORD")).put("expected",repo.plaintext("KEYSTORE_PASSWORD"));try(FileOutputStream out=new FileOutputStream(new File(runner.getTargetContext().getCacheDir(),"synthetic-sealed-box.json"))){out.write(evidence.toString().getBytes(StandardCharsets.UTF_8));}
        }
        check.test(Arrays.equals(originalProviders,java.security.Security.getProviders()),"signing import does not register or replace global security providers");
        SigningImport disposable=fixture(runner);byte[] store=disposable.store,password=disposable.password;disposable.close();check.test(allZero(store)&&allZero(password)&&disposable.store==null,"imported signing buffers are cleared on close");
    }
    private static boolean allZero(byte[] value){for(byte b:value)if(b!=0)return false;return true;}
}

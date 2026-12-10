package org.morpheflow.manager;

import android.content.Context;
import android.graphics.*;
import org.json.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import javax.net.ssl.HttpsURLConnection;

/** Public presentation data only: never loads patch code, credentials or selection values. */
final class SourceAppearance {
    private static final ExecutorService images=Executors.newFixedThreadPool(2);
    private static final Map<String,Bitmap> bitmaps=new ConcurrentHashMap<>();
    private static final Map<String,Long> failures=new ConcurrentHashMap<>();
    private static final Set<String> fetching=ConcurrentHashMap.newKeySet();
    private static final Map<String,String> TITLES=new HashMap<>();
    static {
        TITLES.put("morpheapp/morphe-patches","Morphe Patches");
        TITLES.put("crimera/piko","Piko");
        TITLES.put("rushiranpise/morphe-patches","Doom's Morphe Patches");
        TITLES.put("arandomhooman/hoomans-morphe-patches","Hooman's Morphe Patches");
        TITLES.put("ajstrick81/morphe-androidtv-patches","ajstrick81 Patches");
        TITLES.put("amfakh/fakh-patches","Fakh Patches");
        TITLES.put("hxreborn/morphe-patches","hxreborn’s patches");
        TITLES.put("semicoloncolonel/mobile-morphe-patches","Mobile Morphe Patches");
    }
    static String title(String repo){String known=TITLES.get(repo.toLowerCase(Locale.ROOT));return known==null?repo.substring(repo.indexOf('/')+1):known;}
    static String title(JSONObject source){String repo=source.optString("repository");return source.optBoolean("privateBundle")?source.optString("name","Fuente privada"):title(repo);}
    static boolean official(String repo){return repo.equalsIgnoreCase("MorpheApp/morphe-patches");}
    static int order(String repo){String[] names={"morpheapp/morphe-patches","crimera/piko","rushiranpise/morphe-patches","arandomhooman/hoomans-morphe-patches","ajstrick81/morphe-androidtv-patches","amfakh/fakh-patches","hxreborn/morphe-patches","semicoloncolonel/mobile-morphe-patches"};for(int i=0;i<names.length;i++)if(names[i].equalsIgnoreCase(repo))return i;return 100;}
    static String relative(String stamp,long now){
        if(stamp.isEmpty())return "";
        try{long time=java.time.Instant.parse(stamp).toEpochMilli(),age=now-time;if(age<0)return "";long hours=age/3600000,days=age/86400000;
            if(hours==0)return "Hace unos minutos";if(hours<24)return "Hace "+hours+" h";if(days<7)return "Hace "+days+" d";
            java.text.SimpleDateFormat f=new java.text.SimpleDateFormat("d 'de' MMMM",new Locale("es"));if(java.time.Instant.ofEpochMilli(now).atZone(java.time.ZoneId.systemDefault()).getYear()!=java.time.Instant.ofEpochMilli(time).atZone(java.time.ZoneId.systemDefault()).getYear())f=new java.text.SimpleDateFormat("d 'de' MMMM 'de' yyyy",new Locale("es"));return f.format(new Date(time));
        }catch(Exception ignored){return "";}
    }
    static String subtitle(JSONObject source){String version=source.optString("latest").replaceFirst("^v(?=[0-9])","");String date=relative(source.optString("published_at"),System.currentTimeMillis());return (version.isEmpty()?"Versión sin comprobar":version)+(date.isEmpty()?"":" • "+date);}
    static String rawUrl(String repo,String ref,String file){if(GitHubClient.repository(repo)==null||!ref.matches("[A-Za-z0-9._-]{1,120}")||!file.matches("patches-(?:list\\.json|bundle\\.png)"))throw new IllegalArgumentException("Metadatos no compatibles");return "https://raw.githubusercontent.com/"+repo+"/"+ref+"/"+file;}
    static byte[] read(String address,int max)throws Exception{
        URL url=new URL(address);for(int hop=0;hop<3;hop++){
            if(!url.getProtocol().equals("https")||url.getUserInfo()!=null||(url.getPort()!=-1&&url.getPort()!=443)||url.getRef()!=null)throw new IOException("Dirección pública no válida");
            String host=url.getHost();if(!host.equals("raw.githubusercontent.com")&&!host.equals("github.com")&&!host.equals("avatars.githubusercontent.com"))throw new IOException("Servidor público no compatible");
            HttpsURLConnection c=(HttpsURLConnection)url.openConnection();c.setInstanceFollowRedirects(false);c.setConnectTimeout(6000);c.setReadTimeout(8000);c.setRequestProperty("User-Agent","MorpheFlow-Source-Presentation");
            try{int status=c.getResponseCode();if(status==301||status==302){URL next=new URL(url,c.getHeaderField("Location"));if(!host.equals("github.com")||!next.getHost().equals("avatars.githubusercontent.com"))throw new IOException("Redirección no compatible");url=next;continue;}if(status!=200)throw new IOException("Metadatos públicos no disponibles");if(c.getContentLengthLong()>max)throw new IOException("Metadatos demasiado grandes");
                long until=System.nanoTime()+15000000000L;try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1){if(out.size()+n>max||System.nanoTime()>until||Thread.currentThread().isInterrupted())throw new IOException("Metadatos incompletos");out.write(b,0,n);}return out.toByteArray();}
            }finally{c.disconnect();}
        }throw new IOException("Demasiadas redirecciones");
    }
    static JSONArray selectedDetails(JSONObject catalog,String version,String pkg,JSONArray selected)throws Exception{
        if(!catalog.optString("version").replaceFirst("^v","").equals(version.replaceFirst("^v","")))throw new IOException("El catálogo pertenece a otra versión");
        JSONArray all=catalog.getJSONArray("patches"),out=new JSONArray();if(all.length()>5000)throw new IOException("Catálogo demasiado grande");
        for(int i=0;i<selected.length();i++){String name=selected.getString(i);JSONObject detail=new JSONObject().put("name",name);for(int n=0;n<all.length();n++){JSONObject patch=all.getJSONObject(n);if(!name.equals(patch.optString("name")))continue;
                JSONArray compatible=patch.optJSONArray("compatiblePackages");JSONObject target=null;boolean universal=compatible==null||compatible.length()==0;if(compatible!=null)for(int j=0;j<compatible.length();j++)if(pkg.equals(compatible.getJSONObject(j).optString("packageName")))target=compatible.getJSONObject(j);if(!universal&&target==null)continue;
                detail.put("description",patch.optString("description","")).put("default",patch.optBoolean("default",true));JSONArray versions=new JSONArray();if(target!=null){JSONArray targets=target.optJSONArray("targets");if(targets!=null)for(int j=0;j<Math.min(targets.length(),100);j++){JSONObject t=targets.getJSONObject(j);versions.put(new JSONObject().put("version",t.optString("version")).put("experimental",t.optBoolean("isExperimental",false)));}else{JSONArray old=target.optJSONArray("versions");if(old!=null)for(int j=0;j<Math.min(old.length(),100);j++)versions.put(new JSONObject().put("version",old.getString(j)).put("experimental",false));}detail.put("color",target.optString("appIconColor",""));}detail.put("versions",versions);
                JSONArray options=patch.optJSONArray("options"),definitions=new JSONArray();if(options!=null)for(int j=0;j<Math.min(options.length(),100);j++){JSONObject option=options.getJSONObject(j);definitions.put(new JSONObject().put("title",option.optString("title",option.optString("key","Opción"))).put("description",option.optString("description","")));}detail.put("options",definitions);break;
            }out.put(detail);
        }return out;
    }
    static void boundedCatalog(String text){
        if(text.length()>2097152)throw new IllegalArgumentException("Catálogo demasiado grande");boolean quoted=false,escaped=false;int depth=0;
        for(char value:text.toCharArray()){if(quoted){if(escaped)escaped=false;else if(value=='\\')escaped=true;else if(value=='"')quoted=false;}else if(value=='"')quoted=true;else if(value=='{'||value=='['){if(++depth>48)throw new IllegalArgumentException("Catálogo demasiado complejo");}else if(value=='}'||value==']')depth--;}
    }
    static void enrich(Context c,JSONArray sources){for(int i=0;i<sources.length();i++)try{
            JSONObject source=sources.getJSONObject(i);if(source.optBoolean("privateBundle"))continue;String repo=source.getString("repository"),version=source.optString("latest");if(version.isEmpty())continue;
            String key=AppCatalog.digest(repo.toLowerCase(Locale.ROOT)+"/"+version);File dir=new File(c.getCacheDir(),"source-descriptions");dir.mkdirs();File file=new File(dir,key+".json");JSONObject catalog=null;
            if(file.isFile()&&file.length()<4194304)try{catalog=new JSONObject(new String(java.nio.file.Files.readAllBytes(file.toPath()),StandardCharsets.UTF_8));}catch(Exception ignored){}
            if(catalog==null){byte[] data=null;for(String ref:new String[]{version,"main"})try{byte[] candidate=read(rawUrl(repo,ref,"patches-list.json"),2097152);String text=new String(candidate,StandardCharsets.UTF_8);boundedCatalog(text);JSONObject candidateCatalog=new JSONObject(text);if(!candidateCatalog.optString("version").replaceFirst("^v","").equals(version.replaceFirst("^v","")))continue;catalog=candidateCatalog;data=candidate;break;}catch(Exception absent){}if(catalog==null)continue;try(FileOutputStream out=new FileOutputStream(file)){out.write(data);}}

            JSONArray apps=source.getJSONArray("apps");for(int a=0;a<apps.length();a++){JSONObject app=apps.getJSONObject(a);app.put("details",selectedDetails(catalog,version,app.getString("package"),app.getJSONArray("patches")));}
        }catch(Exception unavailable){/* Names remain available; absent metadata is never fabricated. */}}
    static Bitmap cached(String repo){return bitmaps.get(repo.toLowerCase(Locale.ROOT));}
    static void image(Context context,String repo,Runnable ready){String key=repo.toLowerCase(Locale.ROOT);if(GitHubClient.repository(repo)==null||bitmaps.containsKey(key)||System.currentTimeMillis()-failures.getOrDefault(key,0L)<3600000||!fetching.add(key))return;Context c=context.getApplicationContext();images.execute(()->{try{
                File dir=new File(c.getCacheDir(),"source-avatars");dir.mkdirs();File file=new File(dir,AppCatalog.digest(key)+".png");byte[] data=null;if(file.isFile()&&file.length()<1048576)data=java.nio.file.Files.readAllBytes(file.toPath());
                if(data==null){try{data=read(rawUrl(repo,"main","patches-bundle.png"),1048576);}catch(Exception absent){data=read("https://github.com/"+repo.split("/")[0]+".png?size=128",1048576);}}
                BitmapFactory.Options size=new BitmapFactory.Options();size.inJustDecodeBounds=true;BitmapFactory.decodeByteArray(data,0,data.length,size);if(size.outWidth<1||size.outHeight<1||size.outWidth>4096||size.outHeight>4096)throw new IOException("Icono no válido");size.inJustDecodeBounds=false;size.inSampleSize=Math.max(1,Math.max(size.outWidth,size.outHeight)/192);Bitmap bitmap=BitmapFactory.decodeByteArray(data,0,data.length,size);if(bitmap!=null){bitmaps.put(key,bitmap);try(FileOutputStream out=new FileOutputStream(file)){bitmap.compress(Bitmap.CompressFormat.PNG,100,out);}}
            }catch(Exception ignored){failures.put(key,System.currentTimeMillis());}finally{fetching.remove(key);new android.os.Handler(android.os.Looper.getMainLooper()).post(ready);}});}
    static int accent(String repo){if(official(repo))return 0xFF0099AD;Bitmap b=cached(repo);if(b==null)return 0xFF606068;int[] counts=new int[24];long[] r=new long[24],g=new long[24],bl=new long[24];float[] hsv=new float[3];for(int y=0;y<b.getHeight();y+=3)for(int x=0;x<b.getWidth();x+=3){int p=b.getPixel(x,y);Color.colorToHSV(p,hsv);if(Color.alpha(p)<128||hsv[1]<.2f||hsv[2]<.15f||hsv[2]>.95f&&hsv[1]<.3f)continue;int bin=Math.min(23,(int)(hsv[0]/15));int w=Math.max(1,(int)(hsv[1]*10));counts[bin]+=w;r[bin]+=Color.red(p)*w;g[bin]+=Color.green(p)*w;bl[bin]+=Color.blue(p)*w;}int best=0;for(int i=1;i<24;i++)if(counts[i]>counts[best])best=i;if(counts[best]==0)return 0xFF606068;return Color.rgb((int)(r[best]/counts[best]),(int)(g[best]/counts[best]),(int)(bl[best]/counts[best]));}
}

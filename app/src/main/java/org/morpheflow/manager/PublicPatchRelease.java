package org.morpheflow.manager;

import org.json.*;
import javax.net.ssl.HttpsURLConnection;
import java.net.URL;
import java.io.*;
import java.nio.*;
import java.nio.charset.*;

/** Public metadata only. Never accepts account credentials or changes approved source identities. */
final class PublicPatchRelease {
    interface Reader {Reply get(String url)throws Exception;}
    static final class Reply {
        final int code;final String location,body;
        Reply(int code,String location,String body){this.code=code;this.location=location;this.body=body;}
    }
    static boolean repositoryIdRedirect(String url){return url!=null&&url.matches("https://api\\.github\\.com/repositories/[1-9][0-9]*/releases/latest");}
    static JSONObject latest(String repository)throws Exception {return latest(repository,PublicPatchRelease::readPublic);}
    static JSONObject latest(String repository,Reader reader)throws Exception {
        String normalized=GitHubClient.repository(repository);if(normalized==null)throw new IllegalArgumentException("Fuente de parches no compatible.");
        Reply reply=reader.get("https://api.github.com/repos/"+normalized+"/releases/latest");
        if(reply.code==301){
            if(!repositoryIdRedirect(reply.location))throw new IOException("GitHub no devuelve una redirección pública compatible para esta fuente.");
            reply=reader.get(reply.location);
        }
        if(reply.code!=200)throw new GitHubClient.GitHubFailure(reply.code,GitHubClient.message(reply.code));
        BridgeSelections.boundedJson(reply.body);JSONTokener json=new JSONTokener(reply.body);Object value=json.nextValue();
        if(!(value instanceof JSONObject)||json.nextClean()!=0)throw new IOException("La fuente no devuelve una publicación válida.");
        return (JSONObject)value;
    }
    private static Reply readPublic(String url)throws Exception {
        // Callers construct the first URL; the only redirect is a numeric repository ID on this same host.
        HttpsURLConnection c=(HttpsURLConnection)new URL(url).openConnection();
        c.setRequestMethod("GET");c.setInstanceFollowRedirects(false);c.setUseCaches(false);
        c.setConnectTimeout(12000);c.setReadTimeout(15000);
        c.setRequestProperty("Accept","application/vnd.github+json");
        c.setRequestProperty("X-GitHub-Api-Version","2022-11-28");
        c.setRequestProperty("User-Agent","MorpheFlow-Public-Source-Check");
        try{
            int code=c.getResponseCode();if(code!=200)return new Reply(code,c.getHeaderField("Location"),"");
            if(c.getContentLengthLong()>2097152)throw new IOException("Publicación demasiado grande.");
            long start=System.nanoTime();
            try(InputStream input=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){
                byte[] buffer=new byte[8192];int count;
                while((count=input.read(buffer))!=-1){if(Thread.currentThread().isInterrupted()||out.size()+count>2097152||System.nanoTime()-start>30000000000L)throw new IOException("Publicación incompleta.");out.write(buffer,0,count);}
                String body=StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(out.toByteArray())).toString();
                return new Reply(200,null,body);
            }
        }finally{c.disconnect();}
    }
}

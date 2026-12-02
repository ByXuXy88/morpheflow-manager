package org.morpheflow.manager;
import java.util.*;
import org.json.*;

final class PublicPatchReleaseChecks {
    static void run(AutomationChecks.Check c)throws Exception {
        List<String> calls=new ArrayList<>();String id="https://api.github.com/repositories/123/releases/latest";
        JSONObject direct=PublicPatchRelease.latest("author/source",url->{calls.add(url);return new PublicPatchRelease.Reply(200,null,"{\"tag_name\":\"v1\"}");});
        c.test(direct.getString("tag_name").equals("v1")&&calls.equals(Arrays.asList("https://api.github.com/repos/author/source/releases/latest")),"public source reads its exact latest release endpoint");
        calls.clear();JSONObject moved=PublicPatchRelease.latest("old/source",url->{calls.add(url);return calls.size()==1?new PublicPatchRelease.Reply(301,id,""):new PublicPatchRelease.Reply(200,null,"{\"tag_name\":\"v2\"}");});
        c.test(moved.getString("tag_name").equals("v2")&&calls.equals(Arrays.asList("https://api.github.com/repos/old/source/releases/latest",id)),"renamed source follows one same-host numeric repository identity");
        for(String bad:new String[]{"https://evil.test/repositories/123/releases/latest","http://api.github.com/repositories/123/releases/latest","https://api.github.com@evil.test/repositories/123/releases/latest","https://api.github.com:444/repositories/123/releases/latest","https://api.github.com/repos/other/source/releases/latest",id+"?token=secret",id+"#fragment","https://api.github.com/repositories/123/../456/releases/latest",null}){
            calls.clear();boolean failed=false;try{PublicPatchRelease.latest("old/source",url->{calls.add(url);return new PublicPatchRelease.Reply(301,bad,"");});}catch(java.io.IOException expected){failed=true;}
            c.test(failed&&calls.size()==1,"reject unsupported public redirect before another request");
        }
        calls.clear();boolean failed=false;try{PublicPatchRelease.latest("old/source",url->{calls.add(url);return new PublicPatchRelease.Reply(301,id,"");});}catch(GitHubClient.GitHubFailure expected){failed=expected.code==301;}c.test(failed&&calls.size()==2,"redirect chains stop after the one permitted hop");
        calls.clear();failed=false;try{PublicPatchRelease.latest("bad/../../source",url->{calls.add(url);return null;});}catch(IllegalArgumentException expected){failed=true;}c.test(failed&&calls.isEmpty(),"invalid source identity is rejected before network");
        failed=false;try{PublicPatchRelease.latest("author/source",url->new PublicPatchRelease.Reply(403,null,""));}catch(GitHubClient.GitHubFailure expected){failed=expected.code==403;}c.test(failed,"unavailable source stays unavailable instead of reporting current");
        failed=false;try{PublicPatchRelease.latest("author/source",url->new PublicPatchRelease.Reply(200,null,"{} extra"));}catch(Exception expected){failed=true;}c.test(failed,"malformed public release cannot pass as a valid result");
    }
}

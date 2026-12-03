package org.morpheflow.manager;
import org.json.*;
import java.time.Instant;
import java.util.*;
import android.util.Base64;
import java.nio.charset.StandardCharsets;

final class AutomaticChecksTests {
 static JSONObject run(long at,String event,String status,String branch)throws Exception{return new JSONObject().put("created_at",Instant.ofEpochMilli(at).toString()).put("event",event).put("status",status).put("head_branch",branch);}
 static JSONObject marker(long at)throws Exception{return new JSONObject().put("schemaVersion",1).put("source","morpheflow-manager").put("requestedAt",Instant.ofEpochMilli(at).toString());}
 static final class Backend implements BootstrapService.Api {
  String workflow="name: Engine\non:\n  workflow_dispatch:\n  schedule:\n    - cron: '23 */6 * * *'\npermissions:\n  contents: write\njobs: {}\n";JSONObject marker=new JSONObject();JSONArray changes;int writes;boolean conflict;boolean force;
  Backend()throws Exception{marker.put("schemaVersion",2).put("unknownKeep",true);}
  public JSONObject call(String method,String path,JSONObject body)throws Exception{
   if(method.equals("GET")){
    if(path.isEmpty())return new JSONObject().put("private",true).put("default_branch","main");
    if(path.equals("/git/ref/heads/main"))return new JSONObject().put("object",new JSONObject().put("sha","parent"));
    if(path.equals("/git/commits/parent"))return new JSONObject().put("tree",new JSONObject().put("sha","existing-tree"));
    String text=path.contains("engine.json")?marker.toString():workflow;return new JSONObject().put("encoding","base64").put("content",Base64.encodeToString(text.getBytes(StandardCharsets.UTF_8),Base64.NO_WRAP));
   }
   writes++;if(path.equals("/git/trees")){if(!body.getString("base_tree").equals("existing-tree"))throw new AssertionError();changes=body.getJSONArray("tree");return new JSONObject().put("sha","new-tree");}
   if(path.equals("/git/commits")){if(!body.getJSONArray("parents").getString(0).equals("parent"))throw new AssertionError();return new JSONObject().put("sha","next");}
   if(path.equals("/git/refs/heads/main")){force=body.getBoolean("force");if(conflict)throw new GitHubClient.GitHubFailure(422,"concurrent edit");for(int i=0;i<changes.length();i++){JSONObject f=changes.getJSONObject(i);if(f.getString("path").endsWith("engine.json"))marker=new JSONObject(f.getString("content"));else workflow=f.getString("content");}return new JSONObject();}
   throw new AssertionError("Unexpected operation");
  }
 }
 static void run(AutomationChecks.Check c)throws Exception{
  long now=Instant.parse("2026-12-03T12:00:00Z").toEpochMilli(),h=AutomaticChecks.HOUR;
  c.test(AutomaticChecks.decision(now,new JSONArray(),"main",null).equals("request"),"no automatic history permits one recovery request");
  for(String conclusion:new String[]{"success","failure"}){JSONObject r=run(now-h,"schedule","completed","main").put("conclusion",conclusion);c.test(AutomaticChecks.decision(now,new JSONArray().put(r),"main",null).equals("recent"),"recent native initiation prevents duplicate builds regardless of outcome");}
  c.test(AutomaticChecks.decision(now,new JSONArray().put(run(now-8*h,"schedule","completed","main")),"main",null).equals("request"),"stale native timer becomes eligible after the grace period");
  c.test(AutomaticChecks.decision(now,new JSONArray().put(run(now-h,"workflow_dispatch","completed","main")),"main",null).equals("request"),"completed manual build cannot mask a stopped automatic timer");
  c.test(AutomaticChecks.decision(now,new JSONArray().put(run(now-h,"workflow_dispatch","in_progress","main")),"main",null).equals("busy"),"running manual build is protected from a duplicate request");
  c.test(AutomaticChecks.decision(now,new JSONArray().put(run(now-h,"schedule","completed","other")),"main",null).equals("request"),"another branch does not count as a production automatic check");
  JSONObject push=run(now-h,"push","completed","main").put("head_commit",new JSONObject().put("message",AutomaticChecks.MESSAGE));c.test(AutomaticChecks.decision(now,new JSONArray().put(push),"main",null).equals("recent"),"recovery-triggered push counts as an automatic initiation");
  push.getJSONObject("head_commit").put("message","Unrelated edit");c.test(AutomaticChecks.decision(now,new JSONArray().put(push),"main",null).equals("request"),"unrelated repository pushes cannot hide a missing timer");
  c.test(AutomaticChecks.decision(now,new JSONArray(),"main",marker(now-h)).equals("pending"),"recent remote request survives process death and prevents duplicate commits");
  c.test(AutomaticChecks.decision(now,new JSONArray(),"main",marker(now-7*h)).equals("request"),"expired remote request may be renewed");
  c.test(AutomaticChecks.decision(now,new JSONArray(),"main",marker(now+h)).equals("clock"),"future remote time fails closed without writing");
  c.test(AutomaticChecks.decision(now,new JSONArray(),"main",marker(now).put("source","other")).equals("review"),"unowned request file is never overwritten");
  c.test(AutomaticChecks.decision(now,new JSONArray().put(run(now+h,"schedule","completed","main")),"main",null).equals("clock"),"future workflow time requires review rather than extra builds");
  Backend backend=new Backend();String before=backend.workflow;AutomaticChecks.prepare(backend);c.test(backend.writes==3&&backend.changes.length()==2&&!backend.force,"support upgrade is atomic and never force pushes");
  Set<String> paths=new HashSet<>();for(int i=0;i<backend.changes.length();i++)paths.add(backend.changes.getJSONObject(i).getString("path"));c.test(paths.equals(new HashSet<>(Arrays.asList(".github/workflows/reddit.yml",".morpheflow/engine.json"))),"upgrade changes only workflow and capability marker, never profiles or signing");
  c.test(backend.marker.getBoolean("unknownKeep")&&backend.marker.getBoolean("automaticCheckRequests")&&backend.workflow.contains("23 */6 * * *"),"upgrade preserves native schedule and unknown engine fields");
  c.test(backend.workflow.contains("branches: [main]")&&backend.workflow.contains("      - '"+AutomaticChecks.PATH+"'"),"push trigger is limited to the exact request file on main");
  int writes=backend.writes;AutomaticChecks.prepare(backend);c.test(backend.writes==writes,"already supported engine is not rewritten");
  Backend custom=new Backend();custom.workflow=before.replace("  workflow_dispatch:","  push:\n  workflow_dispatch:");boolean rejected=false;try{AutomaticChecks.prepare(custom);}catch(IllegalArgumentException expected){rejected=true;}c.test(rejected&&custom.writes==0,"custom push behavior is not silently replaced");
  Backend conflict=new Backend();conflict.conflict=true;rejected=false;try{AutomaticChecks.prepare(conflict);}catch(GitHubClient.GitHubFailure expected){rejected=true;}c.test(rejected&&!conflict.marker.has("automaticCheckRequests")&&!conflict.force,"concurrent repository edits are preserved");
 }
 static void durability(android.content.Context base,AutomationChecks.Check c)throws Exception{
  if(!Arrays.asList("ranchu","goldfish").contains(android.os.Build.HARDWARE))throw new IllegalStateException("Fixture is emulator-only");
  android.content.Context context=new android.content.ContextWrapper(base){public android.content.SharedPreferences getSharedPreferences(String name,int mode){return super.getSharedPreferences(name+"_recovery_test_only",mode);}public android.content.Context getApplicationContext(){return this;}};
  android.app.job.JobScheduler jobs=base.getSystemService(android.app.job.JobScheduler.class);android.app.job.JobInfo bridge=jobs.getPendingJob(MorpheBridge.JOB),startup=jobs.getPendingJob(AutomaticChecks.STARTUP_JOB);
  context.getSharedPreferences("manager_state",0).edit().putString("github_repository","example/automation").commit();context.getSharedPreferences("morphe_bridge",0).edit().putString("folder","content://fixture/folder").commit();AutomaticChecks.prefs(context).edit().clear().commit();
  java.io.File file=new java.io.File(base.getDataDir(),"shared_prefs/automatic_checks_recovery_test_only.xml");
  try{AutomaticChecks.enable(context,"example/automation",true);String xml=new String(java.nio.file.Files.readAllBytes(file.toPath()),StandardCharsets.UTF_8);c.test(xml.contains("enabled_repository")&&xml.contains("example/automation"),"opt-in is durably written before the initial job is scheduled");AutomaticChecks.enable(context,"example/automation",false);xml=new String(java.nio.file.Files.readAllBytes(file.toPath()),StandardCharsets.UTF_8);c.test(!xml.contains("enabled_repository"),"opt-out is durably written before cancelling startup work");}
  finally{jobs.cancel(AutomaticChecks.STARTUP_JOB);if(startup!=null)jobs.schedule(startup);jobs.cancel(MorpheBridge.JOB);if(bridge!=null)jobs.schedule(bridge);for(String name:new String[]{"manager_state","morphe_bridge","automatic_checks"})context.getSharedPreferences(name,0).edit().clear().commit();}
 }

}

package org.morpheflow.manager;
import org.json.*;
final class SourceAppearanceChecks {
 static void run(AutomationChecks.Check c)throws Exception{
  JSONObject one=new JSONObject().put("name","Shared").put("description","For the other app").put("compatiblePackages",new JSONArray().put(new JSONObject().put("packageName","org.example.other")));
  JSONObject two=new JSONObject().put("name","Shared").put("description","Correct app description").put("compatiblePackages",new JSONArray().put(new JSONObject().put("packageName","org.example.reader").put("targets",new JSONArray().put(new JSONObject().put("version","1.2").put("isExperimental",true))))).put("options",new JSONArray().put(new JSONObject().put("title","Name").put("description","Public definition").put("value","not-a-selected-value").put("default","not-a-selected-default")));
  JSONObject catalog=new JSONObject().put("version","1.0").put("patches",new JSONArray().put(one).put(two).put(new JSONObject().put("name","Unselected").put("description","Must not appear")));
  String before=catalog.toString();JSONArray rows=SourceAppearance.selectedDetails(catalog,"v1.0","org.example.reader",new JSONArray().put("Shared").put("Removed patch"));
  c.test(rows.length()==2&&rows.getJSONObject(0).getString("description").equals("Correct app description"),"same-name patch metadata is matched to its compatible app");
  c.test(!rows.toString().contains("Must not appear")&&!rows.toString().contains("For the other app"),"only selected compatible patch definitions enter the display");
  c.test(!rows.toString().contains("not-a-selected")&&!rows.toString().contains("default\":\""),"option definitions omit values and defaults");
  c.test(rows.getJSONObject(0).getJSONArray("versions").getJSONObject(0).getBoolean("experimental"),"experimental compatibility remains distinct from stable versions");
  c.test(!rows.getJSONObject(1).has("description")&&rows.getJSONObject(1).getString("name").equals("Removed patch"),"a removed selected patch remains visible without invented metadata");
  c.test(before.equals(catalog.toString()),"display projection does not mutate public catalog");
  boolean rejected=false;try{SourceAppearance.selectedDetails(catalog,"2.0","org.example.reader",new JSONArray());}catch(java.io.IOException expected){rejected=true;}c.test(rejected,"metadata from another release cannot label this source version");
  rejected=false;try{SourceAppearance.rawUrl("owner/repo","../main","patches-list.json");}catch(IllegalArgumentException expected){rejected=true;}c.test(rejected,"public metadata cannot traverse release paths");
  rejected=false;try{SourceAppearance.rawUrl("owner/repo?token=bad","main","patches-list.json");}catch(IllegalArgumentException expected){rejected=true;}c.test(rejected,"public metadata source identity cannot carry credentials");
  long now=java.time.Instant.parse("2026-12-03T15:00:00Z").toEpochMilli();c.test(SourceAppearance.relative("2026-12-03T11:00:00Z",now).equals("Hace 4 h"),"source subtitle reflects release time");
  c.test(SourceAppearance.relative("2030-01-01T00:00:00Z",now).isEmpty()&&SourceAppearance.relative("invalid",now).isEmpty(),"invalid or future release dates do not fabricate elapsed time");
 }
}

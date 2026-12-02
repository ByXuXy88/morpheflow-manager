package org.morpheflow.manager;
import org.json.*;

/** Fake private repositories only. No activities, files, credentials or network. */
final class SetupStatusChecks {
    static BootstrapChecks.Fake engine()throws Exception {BootstrapChecks.Fake f=new BootstrapChecks.Fake();f.files.put(".morpheflow/engine.json","{\"schemaVersion\":2}");return f;}
    static void run(AutomationChecks.Check check)throws Exception {
        BootstrapChecks.Fake empty=new BootstrapChecks.Fake();empty.initialized=false;
        BootstrapService.SetupState state=new BootstrapService(empty).inspectState();check.test(!state.engine&&state.nextStep()==2&&empty.writes==0,"empty repository gives next step without creating anything");
        BootstrapChecks.Fake available=new BootstrapChecks.Fake();available.files.put("README.md","keep");state=new BootstrapService(available).inspectState();check.test(!state.engine&&available.writes==0&&available.files.get("README.md").equals("keep"),"available repository is checked read-only");
        BootstrapChecks.Fake publicRepo=new BootstrapChecks.Fake();publicRepo.privateRepo=false;BootstrapChecks.reject(check,()->new BootstrapService(publicRepo).inspectState(),"public repository cannot appear ready");
        BootstrapChecks.Fake project=new BootstrapChecks.Fake();project.files.put("app/main.py","existing");BootstrapChecks.reject(check,()->new BootstrapService(project).inspectState(),"another project is not advertised as safe to initialize");
        BootstrapChecks.Fake f=engine();state=new BootstrapService(f).inspectState();check.test(state.engine&&state.signing.equals("missing")&&state.nextStep()==3&&f.writes==0,"engine without signing guides to signing without writes");
        f.files.put(".morpheflow/signing.json","{\"status\":\"pending\"}");state=new BootstrapService(f).inspectState();check.test(state.signing.equals("pending")&&state.nextAction().contains("misma clave"),"interrupted signing gives exact retry guidance");
        f.files.put(".morpheflow/signing.json","{\"status\":\"ready\",\"certificateSha256\":\"bad\"}");state=new BootstrapService(f).inspectState();check.test(state.signing.equals("review")&&!state.checklist().contains("✓ 3"),"malformed ready marker is not a green signing step");
        f.files.put(".morpheflow/signing.json",new JSONObject().put("status","ready").put("certificateSha256",String.join("",java.util.Collections.nCopies(64,"a"))).toString());state=new BootstrapService(f).inspectState();check.test(state.signing.equals("ready")&&state.nextStep()==4&&state.nextAction().contains("primera app"),"first-time user with valid signing goes to first app");
        f.files.put("profiles/one.json","{}");f.files.put("profiles/two.json","{}");f.files.put("profiles/.gitkeep","");state=new BootstrapService(f).inspectState();check.test(state.profiles==2&&state.checklist().contains("2 en el repositorio")&&!state.checklist().contains("✓ 4")&&state.nextAction().contains("sin repetir"),"existing users skip repeated setup without implying APK installation or profile validation");
        f.files.remove(".morpheflow/signing.json");state=new BootstrapService(f).inspectState();check.test(state.nextStep()==4&&state.nextAction().contains("no la sustituyas")&&state.checklist().contains("Firma existente · se conserva")&&!state.checklist().contains("✓ 3")&&!state.summary.contains("Falta comprobar"),"legacy setup preserves its existing signing identity without a false pending or verified state");
        check.test(f.writes==0,"all setup status checks preserve repository and secrets");
        f.files.put(".morpheflow/engine.json","{\"schemaVersion\":999}");BootstrapChecks.reject(check,()->new BootstrapService(f).inspectState(),"unknown engine schema is not marked completed");
    }
}

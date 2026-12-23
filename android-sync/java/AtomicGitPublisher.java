package com.playershype.shared;
import org.json.*;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.*;
/** Git objects are immutable. Only the final non-forced ref update publishes anything. */
public final class AtomicGitPublisher {
 public interface Api {JSONObject request(String method,String path,JSONObject body)throws Exception;}
 public static final String DASHBOARD="docs/app/config.json",APP="docs/app/index.html";
 private final Api api;private final String branch,template;
 private final java.util.function.Consumer<PublicationDiagnostics.Stage> progress;
 public AtomicGitPublisher(Api api,String branch,String template){this(api,branch,template,s->{});}
 AtomicGitPublisher(Api api,String branch,String template,java.util.function.Consumer<PublicationDiagnostics.Stage> progress){this.api=api;this.branch=branch;this.template=template;this.progress=progress;}
 public JSONObject publish(JSONObject bundle)throws Exception{
  progress.accept(PublicationDiagnostics.Stage.VALIDATE);
  String target=bundle.getString("target");if(!Arrays.asList("both","app","dashboard").contains(target))throw new IOException("Destino inválido");
  String json=bundle.getString("config"),html=bundle.getString("html"),revision=bundle.getString("revision"),baseHash=bundle.getString("baseHash");
  PublicationGate.verifyEnvelope(PublicationGate.verifyTemplate(template,html),revision,bundle.getString("sha256"));
  JSONObject config=PublishedConfig.validate(new JSONObject(json));
  PublishedConfig.Snapshot snapshot=PublishedConfig.decodeSnapshot(html);
  JSONObject embedded=snapshot.config;
  if(!revision.equals(config.getString("revision"))||!revision.equals(embedded.getString("revision"))||!PublishedConfig.sha256(json.getBytes(StandardCharsets.UTF_8)).equals(bundle.getString("sha256"))||!Arrays.equals(json.getBytes(StandardCharsets.UTF_8),snapshot.json))throw new IOException("Dashboard y App no contienen la misma revisión");
  progress.accept(PublicationDiagnostics.Stage.CHECK_BASE);
  String head=api.request("GET","/git/ref/heads/"+branch,null).getJSONObject("object").getString("sha");
  String baseTree=api.request("GET","/git/commits/"+head,null).getJSONObject("tree").getString("sha");
  JSONObject tree=api.request("GET","/git/trees/"+baseTree+"?recursive=1",null);if(tree.optBoolean("truncated"))throw new IOException("Árbol de repositorio incompleto");
  String current=find(tree.getJSONArray("tree"),DASHBOARD);if(current==null)throw new IOException("Falta la configuración publicada; no se sobrescribirá el repositorio");
  JSONObject blob=api.request("GET","/git/blobs/"+current,null);byte[] published=Base64.getMimeDecoder().decode(blob.getString("content"));
  if(!PublishedConfig.sha256(published).equals(baseHash))throw new IOException("Hay una publicación más reciente. Importa la versión publicada antes de volver a publicar; tu borrador se conserva.");
  progress.accept(PublicationDiagnostics.Stage.UPLOAD);
  JSONArray entries=new JSONArray();Map<String,String> expected=new LinkedHashMap<>();
  if(!"app".equals(target))add(entries,expected,DASHBOARD,json);
  if(!"dashboard".equals(target))add(entries,expected,APP,html);
  String nextTree=api.request("POST","/git/trees",new JSONObject().put("base_tree",baseTree).put("tree",entries)).getString("sha");
  String commit=api.request("POST","/git/commits",new JSONObject().put("message","PlayersHype · "+target+" · "+revision).put("tree",nextTree).put("parents",new JSONArray().put(head))).getString("sha");
  progress.accept(PublicationDiagnostics.Stage.VERIFY_TREE);
  String verifiedTree=api.request("GET","/git/commits/"+commit,null).getJSONObject("tree").getString("sha");
  JSONObject verified=api.request("GET","/git/trees/"+verifiedTree+"?recursive=1",null);if(verified.optBoolean("truncated"))throw new IOException("No se pudo verificar el árbol publicado");
  for(Map.Entry<String,String> e:expected.entrySet())if(!e.getValue().equals(find(verified.getJSONArray("tree"),e.getKey())))throw new IOException("Commit preparado no coincide; no se actualizó la rama.");
  // Verify immutable contents before attempting the single non-forced ref update.
  progress.accept(PublicationDiagnostics.Stage.UPDATE_REF);
  Exception updateFailure=null;
  try {api.request("PATCH","/git/refs/heads/"+branch,new JSONObject().put("sha",commit).put("force",false));}
  catch(Exception e){updateFailure=e;}
  progress.accept(PublicationDiagnostics.Stage.CONFIRM_REF);
  String observed;
  try {observed=api.request("GET","/git/ref/heads/"+branch,null).getJSONObject("object").getString("sha");}
  catch(Exception e){throw new IOException("No se pudo confirmar el estado remoto. Revisa el historial antes de reintentar.",e);}
  if(!commit.equals(observed))throw new IOException("No se confirmó la publicación. Carga la versión remota antes de reintentar.",updateFailure);
  progress.accept(PublicationDiagnostics.Stage.CONFIRMED);
  return new JSONObject().put("ok",true).put("verified",true).put("target",target).put("revision",revision).put("commit",commit).put("paths",new JSONArray(expected.keySet()));
 }
 private void add(JSONArray entries,Map<String,String> expected,String path,String content)throws Exception{
  byte[] bytes=content.getBytes(StandardCharsets.UTF_8);String sha=api.request("POST","/git/blobs",new JSONObject().put("encoding","base64").put("content",Base64.getEncoder().encodeToString(bytes))).getString("sha");
  if(!sha.equals(PublishedConfig.blobSha(bytes)))throw new IOException("GitHub recibió contenido diferente");
  expected.put(path,sha);entries.put(new JSONObject().put("path",path).put("mode","100644").put("type","blob").put("sha",sha));
 }
 private static String find(JSONArray tree,String path)throws Exception{for(int i=0;i<tree.length();i++){JSONObject e=tree.getJSONObject(i);if(path.equals(e.optString("path")))return e.getString("sha");}return null;}
}

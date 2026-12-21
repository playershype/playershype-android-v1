package com.playershype.shared;
import org.json.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import java.util.regex.*;
import java.util.zip.GZIPInputStream;
/** Bounded decoder for a public V2 snapshot embedded in the separate app HTML. */
public final class PublishedConfig {
 public static final int LIMIT=24*1024*1024;
 private static final Pattern PRIVATE_FIELD=Pattern.compile("(?i).*(token|password|secret|authorization|promptMaestro|hypeScoreWeights|postRaceCalibration|rawSources|operationalNotes|baseScore|tacticalAdjustment).*");
 private static final Pattern EXECUTABLE=Pattern.compile("<\\s*/?\\s*(script|iframe|object)\\b|javascript:",Pattern.CASE_INSENSITIVE);
 public static JSONObject validate(JSONObject c)throws Exception{
  if(c.optInt("schemaVersion")!=2||c.optJSONObject("home")==null||c.optJSONArray("tracks")==null||c.optJSONObject("raceDays")==null||c.optJSONObject("hypepredict")==null||c.optString("revision").isEmpty())throw new IOException("Configuración V2 incompleta");
  inspect(c,0);validatePublicationLineage(c.getJSONObject("hypepredict"));return c;
 }
 private static final String STRICT_PROFILE="hypepredict-v2-15equal-ordinal-v1";
 private static String optionalText(JSONObject object,String key,String pattern)throws IOException{
  if(!object.has(key)||object.isNull(key)||"".equals(object.opt(key)))return "";
  Object value=object.opt(key);
  if(!(value instanceof String)||!((String)value).matches(pattern))throw new IOException("Metadato público inválido: "+key);
  return (String)value;
 }
 private static void validatePublicationLineage(JSONObject hp)throws Exception{
  JSONObject analyses=hp.optJSONObject("analyses");if(analyses==null)return;
  for(Iterator<String> it=analyses.keys();it.hasNext();){
   JSONObject a=analyses.optJSONObject(it.next());if(a==null)continue;
   String profile=optionalText(a,"publicationProfile","(?i)[a-z0-9-]{1,96}");
   String engine=optionalText(a,"engineVersion","V[0-9]+(?:\\.[0-9]+)*(?:-[A-Z0-9]+)?");
   optionalText(a,"sourceHash","(?i)[0-9a-f]{64}");
   boolean strict=STRICT_PROFILE.equals(profile);
   if((strict&&!engine.isEmpty()&&!"V2.0".equals(engine))||("V2.0".equals(engine)&&!strict))throw new IOException("Perfil y engineVersion distintos");
   if(!strict)continue; // Legacy snapshots have no newly asserted methodology.
   if(!Boolean.TRUE.equals(a.opt("preRaceFrozen")))throw new IOException("Falta indicador preRaceFrozen");
   JSONArray horses=a.optJSONArray("horses"),board=a.optJSONArray("hypeBoard");
   if(horses==null||board==null||horses.length()<4||horses.length()!=board.length())throw new IOException("HypeBoard incompleto");
   Map<String,JSONObject> byNumber=new HashMap<>();Set<String> seen=new HashSet<>();
   String[] roles={"Select","Contendiente","Tapada","Huevazo"},keys={"select","rival","sleeper","huevazo"};
   JSONObject q=a.optJSONObject("quickHits");double previous=Double.POSITIVE_INFINITY;
   for(int i=0;i<horses.length();i++){
    JSONObject h=horses.getJSONObject(i);String n=h.optString("programNumber");
    if(!n.matches("[0-9]+[A-Za-z]?")||byNumber.put(n,h)!=null)throw new IOException("Ejemplar duplicado o inválido");
   }
   for(int i=0;i<board.length();i++){
    JSONObject b=board.getJSONObject(i);String n=b.optString("programNumber");JSONObject h=byNumber.get(n);
    if(h==null||!seen.add(n)||b.optInt("rank")!=i+1||!n.equals(horses.getJSONObject(i).optString("programNumber")))throw new IOException("HypeBoard duplicado, ajeno o fuera de orden");
    Object raw=h.opt("hypeScore"),boardScore=b.opt("hypeScore");if(!(raw instanceof Number)||!(boardScore instanceof Number))throw new IOException("HypeScore inválido");
    double score=((Number)raw).doubleValue();
    if(Double.isNaN(score)||Double.isInfinite(score)||score<0||score>10||Math.abs(score*10-Math.round(score*10))>1e-8||score!=((Number)boardScore).doubleValue()||score>previous)throw new IOException("HypeScore inválido");
    previous=score;
    if(i<4){JSONObject hit=q==null?null:q.optJSONObject(keys[i]);if(!roles[i].equals(h.optString("role"))||hit==null||!n.equals(hit.optString("programNumber")))throw new IOException("Roles ordinales incompatibles");}
   }
  }
 }
 private static void inspect(Object v,int depth)throws Exception{
  if(depth>28)throw new IOException("Configuración demasiado profunda");
  if(v instanceof JSONObject){JSONObject o=(JSONObject)v;for(Iterator<String> i=o.keys();i.hasNext();){String k=i.next();if(PRIVATE_FIELD.matcher(k).matches())throw new IOException("Campo privado bloqueado");inspect(o.get(k),depth+1);}}
  else if(v instanceof JSONArray){JSONArray a=(JSONArray)v;for(int i=0;i<a.length();i++)inspect(a.get(i),depth+1);}
  else if(v instanceof String&&EXECUTABLE.matcher((String)v).find())throw new IOException("Contenido ejecutable bloqueado");
 }
 public static final class Snapshot {
  public final JSONObject config;
  public final byte[] json;
  Snapshot(JSONObject config,byte[] json){this.config=config;this.json=json;}
 }
 public static JSONObject decode(String html)throws Exception{return decodeSnapshot(html).config;}
 public static Snapshot decodeSnapshot(String html)throws Exception{
  Matcher m=Pattern.compile("<script\\b[^>]*\\bid=['\"]phPublishedConfig['\"][^>]*>(.*?)</script\\s*>",Pattern.CASE_INSENSITIVE|Pattern.DOTALL).matcher(html);
  if(!m.find())throw new IOException("Falta la configuración de la app");JSONObject e=new JSONObject(m.group(1));
  if(!"gzip-base64".equals(e.optString("encoding")))throw new IOException("Formato de publicación incompatible");
  byte[] compressed=Base64.getDecoder().decode(e.getString("data"));ByteArrayOutputStream out=new ByteArrayOutputStream();
  try(InputStream in=new GZIPInputStream(new ByteArrayInputStream(compressed))){byte[] b=new byte[8192];int n,total=0;while((n=in.read(b))!=-1){total+=n;if(total>LIMIT)throw new IOException("Publicación demasiado grande");out.write(b,0,n);}}
  byte[] json=out.toByteArray();out=null;if(!sha256(json).equals(e.getString("sha256")))throw new IOException("Integridad de la publicación inválida");
  JSONObject c=validate(new JSONObject(new String(json,StandardCharsets.UTF_8)));if(!c.getString("revision").equals(e.getString("revision")))throw new IOException("Revisiones diferentes");return new Snapshot(c,json);
 }
 public static String safeJson(String json) {
  StringBuilder escaped = null;
  String hexDigits = "0123456789abcdef";
  int start = 0;
  for (int i = 0; i < json.length(); i++) {
   char c = json.charAt(i);
   if (!Character.isSurrogate(c)) continue;
   if (escaped == null) escaped = new StringBuilder(json.length());
   escaped.append(json, start, i).append("\\u");
   for (int shift = 12; shift >= 0; shift -= 4) escaped.append(hexDigits.charAt((c >> shift) & 15));
   start = i + 1;
  }
  return escaped == null ? json : escaped.append(json, start, json.length()).toString();
 }
 public static String sha256(byte[] data)throws Exception{return hex(MessageDigest.getInstance("SHA-256").digest(data));}
 public static String blobSha(byte[] data)throws Exception{MessageDigest d=MessageDigest.getInstance("SHA-1");d.update(("blob "+data.length+"\0").getBytes(StandardCharsets.UTF_8));return hex(d.digest(data));}
 private static String hex(byte[] b){StringBuilder s=new StringBuilder();for(byte v:b)s.append(String.format(Locale.ROOT,"%02x",v));return s.toString();}
}

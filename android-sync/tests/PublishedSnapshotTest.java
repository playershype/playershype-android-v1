package com.playershype.shared;
import org.json.*;
import org.junit.Test;
import java.nio.charset.StandardCharsets;
import java.io.ByteArrayOutputStream;
import java.util.Base64;
import java.util.zip.GZIPOutputStream;
import static org.junit.Assert.*;
public class PublishedSnapshotTest {
 private String html(String json,String revision,String hash) throws Exception {
  ByteArrayOutputStream out=new ByteArrayOutputStream();try(GZIPOutputStream zip=new GZIPOutputStream(out)){zip.write(json.getBytes(StandardCharsets.UTF_8));}
  return "<script id=\"phPublishedConfig\" type=\"application/json\">"+new JSONObject().put("encoding","gzip-base64").put("revision",revision).put("sha256",hash).put("data",Base64.getEncoder().encodeToString(out.toByteArray()))+"</script>";
 }
 @Test public void exactVerifiedBytesAreRetainedForStreamingAndAtomicCache() throws Exception {
  String json="{\"schemaVersion\":2,\"revision\":\"r1\",\"home\":{},\"tracks\":[],\"raceDays\":{},\"hypepredict\":{},\"text\":\"Horse \\ud83c\\udfc7 lone \\ud83c\"}";
  byte[] bytes=json.getBytes(StandardCharsets.UTF_8);
  PublishedConfig.Snapshot snapshot=PublishedConfig.decodeSnapshot(html(json,"r1",PublishedConfig.sha256(bytes)));
  assertArrayEquals(bytes,snapshot.json);assertEquals("r1",snapshot.config.getString("revision"));
  assertEquals(new JSONObject(json).getString("text"),snapshot.config.getString("text"));
 }
 @Test public void alteredHashNeverReturnsACacheSnapshot() throws Exception {
  String json="{\"schemaVersion\":2,\"revision\":\"r1\",\"home\":{},\"tracks\":[],\"raceDays\":{},\"hypepredict\":{}}";
  try{PublishedConfig.decodeSnapshot(html(json,"r1","wrong"));fail("Modified data must be rejected");}catch(java.io.IOException expected){assertTrue(expected.getMessage().contains("Integridad"));}
 }
 @Test public void strictPublishedBoardMustBeBijectiveAndPreserveLegacy() throws Exception {
  JSONObject config=new JSONObject("{\"schemaVersion\":2,\"revision\":\"r1\",\"home\":{},\"tracks\":[],\"raceDays\":{},\"hypepredict\":{}}");
  JSONObject a=new JSONObject().put("publicationProfile","hypepredict-v2-15equal-ordinal-v1").put("engineVersion","V2.0").put("preRaceFrozen",true);
  JSONArray horses=new JSONArray(),board=new JSONArray();JSONObject quick=new JSONObject();
  String[] roles={"Select","Contendiente","Tapada","Huevazo","Campo"},keys={"select","rival","sleeper","huevazo"};
  for(int i=0;i<5;i++){
   horses.put(new JSONObject().put("programNumber",i+1).put("role",roles[i]).put("hypeScore",9-i));
   board.put(new JSONObject().put("programNumber",i+1).put("rank",i+1).put("hypeScore",9-i));
   if(i<4)quick.put(keys[i],new JSONObject().put("programNumber",i+1));
  }
  a.put("horses",horses).put("hypeBoard",board).put("quickHits",quick);
  config.getJSONObject("hypepredict").put("analyses",new JSONObject().put("legacy",new JSONObject()).put("new",a));
  assertNotNull(PublishedConfig.validate(config));
  board.getJSONObject(4).put("programNumber",4).put("hypeScore",6);
  try{PublishedConfig.validate(config);fail("Duplicated board must be rejected");}
  catch(java.io.IOException expected){assertTrue(expected.getMessage().contains("HypeBoard"));}
 }
}
